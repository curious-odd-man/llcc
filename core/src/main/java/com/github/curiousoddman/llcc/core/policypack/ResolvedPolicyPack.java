package com.github.curiousoddman.llcc.core.policypack;

import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The flattened, effective result of walking a {@link PolicyPack}'s
 * {@code extends} chain via {@link PolicyPackResolver} — everything a
 * caller (the evaluation engine, reports) needs, with inheritance already
 * resolved so nothing downstream has to walk parent chains again.
 *
 * <p>Immutable; produced only by {@link PolicyPackResolver#resolve}.
 */
public final class ResolvedPolicyPack {

    private final Map<String, ResolvedRule> licenses;
    private final Map<String, String>       aliases;
    private final UnknownLicenseAction      unknown;
    private final List<PackIdentity>        lineage;

    ResolvedPolicyPack(Map<String, ResolvedRule> licenses, Map<String, String> aliases,
                       UnknownLicenseAction unknown, List<PackIdentity> lineage) {
        this.licenses = Collections.unmodifiableMap(new LinkedHashMap<>(licenses));
        this.aliases = Collections.unmodifiableMap(new LinkedHashMap<>(aliases));
        this.unknown = Objects.requireNonNull(unknown, "unknown must not be null");
        this.lineage = List.copyOf(lineage);
    }

    /**
     * The effective per-license rule set: for each license key, whichever
     * pack closest to the resolved (child-most) pack in the chain defines
     * it wins — a rule in a child pack replaces the same key inherited from
     * a parent, and rules a child doesn't override pass through unchanged
     * (requirements-policy-packs.md §10). Each entry's {@link ResolvedRule#getSource()}
     * names exactly which pack it came from.
     */
    public Map<String, ResolvedRule> getLicenses() {
        return licenses;
    }

    /**
     * Convenience lookup for a specific license identifier's resolved rule,
     * equivalent to {@code getLicenses().get(spdxId)} wrapped in an
     * {@link Optional}.
     */
    public Optional<ResolvedRule> decisionFor(String spdxId) {
        return Optional.ofNullable(licenses.get(spdxId));
    }

    /**
     * The effective alias map, merged across the whole chain (root to
     * child); where more than one pack in the chain aliases the same
     * label, the pack closest to the child wins.
     */
    public Map<String, String> getAliases() {
        return aliases;
    }

    /**
     * The effective fallback for a license matching no rule in
     * {@link #getLicenses()}: the {@code unknown:} setting of the pack
     * closest to the child that actually specifies one, walking up the
     * chain if the child (and any nearer ancestors) omit it; defaults to
     * {@link UnknownLicenseAction#UNKNOWN} if no pack in the chain
     * specifies it at all.
     */
    public UnknownLicenseAction getUnknown() {
        return unknown;
    }

    /**
     * The resolved pack's inheritance chain, ordered root (topmost parent)
     * to child (the pack originally passed to {@link PolicyPackResolver#resolve}),
     * for display in a report header (requirements-policy-packs.md §14).
     */
    public List<PackIdentity> getLineage() {
        return lineage;
    }

    /**
     * Returns a copy of this resolved pack with {@link #getUnknown()}
     * replaced, everything else unchanged — mirrors {@code core.policy.Policy#withUnknownAction},
     * for {@code core.evaluation.PolicyPackDecisionSource#withUnknownAction}
     * to build on without needing package-private constructor access.
     */
    public ResolvedPolicyPack withUnknown(UnknownLicenseAction unknown) {
        return new ResolvedPolicyPack(licenses, aliases, unknown, lineage);
    }

    @Override
    public String toString() {
        return "ResolvedPolicyPack{"
                + "licenses=" + licenses
                + ", aliases=" + aliases
                + ", unknown=" + unknown
                + ", lineage=" + lineage
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ResolvedPolicyPack)) {
            return false;
        }
        ResolvedPolicyPack that = (ResolvedPolicyPack) o;
        return licenses.equals(that.licenses)
                && aliases.equals(that.aliases)
                && unknown == that.unknown
                && lineage.equals(that.lineage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(licenses, aliases, unknown, lineage);
    }
}
