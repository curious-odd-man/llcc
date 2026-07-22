package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import com.github.curiousoddman.llcc.core.policypack.Decision;
import com.github.curiousoddman.llcc.core.policypack.PackIdentity;
import com.github.curiousoddman.llcc.core.policypack.ResolvedPolicyPack;
import com.github.curiousoddman.llcc.core.policypack.ResolvedRule;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link PolicyDecisionSource} that wraps a {@code core.policypack.ResolvedPolicyPack}
 * (docs/implementation-plan-packs.md Phase 20) — the new Policy Pack
 * evaluation path. Unlike {@link FlatPolicyDecisionSource}, {@link #attributionFor}
 * returns real provenance: which pack in the {@code extends} lineage
 * actually matched, and the author's {@code reason} text.
 *
 * <p>License identifier matching is case-insensitive, matching {@code Policy}'s
 * own SPDX-compliant behavior (see {@code Policy}'s class javadoc) even
 * though {@code core.policypack.PolicyPack}'s {@code licenses:} map
 * preserves the YAML's original key casing.
 *
 * <p>A rule whose {@link Decision} is {@link Decision#UNKNOWN} matches none
 * of {@link #isAllowed}/{@link #isDenied}/{@link #isWarned} — its build
 * outcome is deliberately "configurable", deferring to {@link #unknownAction()}
 * like an entirely unmatched license would — but {@link #attributionFor}
 * still returns its authored {@code reason}, so
 * {@link DefaultPolicyEvaluator} can use the more specific explanation even
 * though the status comes from the pack-wide fallback.
 */
public final class PolicyPackDecisionSource implements PolicyDecisionSource {

    private final ResolvedPolicyPack        resolved;
    private final PackIdentity              policyIdentity;
    private final Map<String, ResolvedRule> licensesByLowercaseKey;

    public PolicyPackDecisionSource(ResolvedPolicyPack resolved) {
        this.resolved = Objects.requireNonNull(resolved, "resolved must not be null");
        List<PackIdentity> lineage = resolved.getLineage();
        if (lineage.isEmpty()) {
            throw new IllegalArgumentException("resolved.getLineage() must not be empty");
        }
        this.policyIdentity = lineage.get(lineage.size() - 1);

        Map<String, ResolvedRule> byLowercaseKey = new LinkedHashMap<>();
        for (Map.Entry<String, ResolvedRule> entry : resolved.getLicenses()
                                                             .entrySet()) {
            byLowercaseKey.put(entry.getKey()
                                    .toLowerCase(Locale.ROOT), entry.getValue());
        }
        this.licensesByLowercaseKey = Collections.unmodifiableMap(byLowercaseKey);
    }

    /**
     * The wrapped resolved pack, for callers that need to get back to it
     * directly (e.g. to render lineage in a report header).
     */
    public ResolvedPolicyPack getResolvedPolicyPack() {
        return resolved;
    }

    private Optional<ResolvedRule> ruleFor(String licenseIdentifier) {
        if (licenseIdentifier == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(licensesByLowercaseKey.get(licenseIdentifier.toLowerCase(Locale.ROOT)));
    }

    @Override
    public boolean isAllowed(String licenseIdentifier) {
        return ruleFor(licenseIdentifier).map(rule -> rule.getRule()
                                                          .getAction() == Decision.ALLOW)
                                         .orElse(false);
    }

    @Override
    public boolean isDenied(String licenseIdentifier) {
        return ruleFor(licenseIdentifier).map(rule -> rule.getRule()
                                                          .getAction() == Decision.DENY)
                                         .orElse(false);
    }

    @Override
    public boolean isWarned(String licenseIdentifier) {
        return ruleFor(licenseIdentifier).map(rule -> rule.getRule()
                                                          .getAction() == Decision.WARN)
                                         .orElse(false);
    }

    @Override
    public UnknownLicenseAction unknownAction() {
        return resolved.getUnknown();
    }

    @Override
    public Optional<String> resolveAlias(String rawLicenseName) {
        if (rawLicenseName == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(resolved.getAliases()
                                           .get(rawLicenseName));
    }

    @Override
    public Map<String, OverrideConfig> overrides() {
        return Collections.emptyMap();
    }

    @Override
    public Optional<RuleAttribution> attributionFor(String licenseIdentifier) {
        return ruleFor(licenseIdentifier).map(rule -> new RuleAttribution(
                policyIdentity.getId(),
                String.valueOf(policyIdentity.getVersion()),
                rule.getSource()
                    .getId(),
                String.valueOf(rule.getSource()
                                   .getVersion()),
                rule.getRule()
                    .getReason()
        ));
    }

    @Override
    public PolicyDecisionSource withUnknownAction(UnknownLicenseAction unknownAction) {
        return new PolicyPackDecisionSource(resolved.withUnknown(unknownAction));
    }

    @Override
    public String toString() {
        return "PolicyPackDecisionSource{" + policyIdentity + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PolicyPackDecisionSource)) {
            return false;
        }
        PolicyPackDecisionSource that = (PolicyPackDecisionSource) o;
        return resolved.equals(that.resolved);
    }

    @Override
    public int hashCode() {
        return resolved.hashCode();
    }
}
