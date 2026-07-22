package com.github.curiousoddman.llcc.core.policypack;

import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Resolves a {@link PolicyPack}'s {@code extends} chain
 * (requirements-policy-packs.md §10 "Policy Inheritance") into a flattened
 * {@link ResolvedPolicyPack}, given a source-agnostic lookup function for
 * parent packs by id — the caller decides where parents come from (a
 * {@link PolicyPackRegistry}, the filesystem, wherever); this class only
 * knows how to walk the chain once it can ask "what's pack X?".
 *
 * <p>Per §10: <b>parent loaded first, child overrides parent</b>, applied
 * per license key (not "child's whole {@code licenses:} map replaces the
 * parent's") — see {@link ResolvedPolicyPack#getLicenses()}.
 */
public final class PolicyPackResolver {

    /**
     * Resolves {@code pack}'s inheritance chain.
     *
     * @param pack   the child-most pack to resolve — must itself have
     *               {@link PolicyPack#getId()} and {@link PolicyPack#getVersion()}
     *               present, since both are required to build the
     *               {@link ResolvedPolicyPack#getLineage()} entry for every
     *               pack in the chain, including this one
     * @param lookup resolves a parent pack's {@code extends} id to the
     *               {@link PolicyPack} it names, or {@link Optional#empty()}
     *               if no such pack is known
     * @throws PolicyPackValidationException if {@code pack} (or any
     *                                       ancestor) is missing an id or
     *                                       version, if an {@code extends}
     *                                       id can't be resolved via
     *                                       {@code lookup}, or if the chain
     *                                       contains a cycle
     */
    public ResolvedPolicyPack resolve(PolicyPack pack, Function<String, Optional<PolicyPack>> lookup) {
        Objects.requireNonNull(pack, "pack must not be null");
        Objects.requireNonNull(lookup, "lookup must not be null");

        // Walk child -> root first (following `extends`), tracking visited ids to
        // detect cycles, then reverse so the merge below can apply parent-first,
        // child-overrides-parent semantics in a single forward pass.
        List<PolicyPack> childToRoot = new ArrayList<>();
        List<String>     visitedIds  = new ArrayList<>();

        PolicyPack current = pack;
        while (true) {
            String currentId = requireId(current, childToRoot.isEmpty() ? null : visitedIds.get(visitedIds.size() - 1));
            visitedIds.add(currentId);
            childToRoot.add(current);

            Optional<String> parentId = current.getExtends();
            if (parentId.isEmpty()) {
                break;
            }

            if (visitedIds.contains(parentId.get())) {
                List<String> cycle = new ArrayList<>(visitedIds);
                cycle.add(parentId.get());
                throw new PolicyPackValidationException(
                        "Circular policy pack inheritance detected: " + String.join(" extends ", cycle));
            }

            Optional<PolicyPack> parent = lookup.apply(parentId.get());
            if (parent.isEmpty()) {
                throw new PolicyPackValidationException(
                        "Policy pack '" + currentId + "' extends unknown policy pack '" + parentId.get() + "'");
            }
            current = parent.get();
        }

        List<PolicyPack> rootToChild = new ArrayList<>(childToRoot);
        Collections.reverse(rootToChild);

        Map<String, ResolvedRule> licenses = new LinkedHashMap<>();
        Map<String, String>       aliases  = new LinkedHashMap<>();
        List<PackIdentity>        lineage  = new ArrayList<>();
        UnknownLicenseAction      unknown  = null;

        for (PolicyPack p : rootToChild) {
            PackIdentity identity = new PackIdentity(p.getId()
                                                      .get(), requireVersion(p));
            lineage.add(identity);

            for (Map.Entry<String, LicenseRule> entry : p.getLicenses()
                                                         .entrySet()) {
                licenses.put(entry.getKey(), new ResolvedRule(entry.getValue(), identity));
            }
            aliases.putAll(p.getAliases());
            if (p.getUnknown()
                 .isPresent()) {
                unknown = p.getUnknown()
                           .get();
            }
        }
        if (unknown == null) {
            unknown = UnknownLicenseAction.UNKNOWN;
        }

        return new ResolvedPolicyPack(licenses, aliases, unknown, lineage);
    }

    private static String requireId(PolicyPack pack, String describedAsChildOf) {
        return pack.getId()
                   .orElseThrow(() -> new PolicyPackValidationException(
                           "Policy pack" + (describedAsChildOf == null ? "" : " (parent of '" + describedAsChildOf + "')")
                                   + " has no 'id', which is required to resolve inheritance"));
    }

    private static int requireVersion(PolicyPack pack) {
        return pack.getVersion()
                   .orElseThrow(() -> new PolicyPackValidationException(
                           "Policy pack '" + pack.getId()
                                                 .orElse("<unknown>") + "' has no 'version', which is required to resolve inheritance"));
    }
}
