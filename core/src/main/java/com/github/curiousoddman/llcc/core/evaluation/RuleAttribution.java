package com.github.curiousoddman.llcc.core.evaluation;

import java.util.Objects;

/**
 * Provenance of a decision made against a {@code core.policypack.ResolvedPolicyPack}
 * (requirements-policy-packs.md §14 "Reporting": policy name, policy
 * version, inherited policy, rule that matched, explanation).
 *
 * <p>Deliberately holds only primitives/strings, not
 * {@code core.policypack} types directly — same "flattened,
 * generator-agnostic" rationale as {@code core.report.ReportEntry}, since
 * this flows into that layer too (via {@code core.report.ReportPolicyAttribution}).
 *
 * <p>{@link #getPolicyId()}/{@link #getPolicyVersion()} identify the pack a
 * run was actually configured to use (what {@code LicenseCheckerConfig.policyPack}
 * referenced); {@link #getMatchedPolicyId()}/{@link #getMatchedPolicyVersion()}
 * identify whichever pack in that pack's {@code extends} lineage actually
 * defined the rule that matched — which can be an ancestor, not the
 * configured pack itself, when a rule was inherited rather than overridden.
 * {@link #isInherited()} is a convenience for telling the two apart.
 */
public final class RuleAttribution {

    private final String policyId;
    private final String policyVersion;
    private final String matchedPolicyId;
    private final String matchedPolicyVersion;
    private final String reason;

    public RuleAttribution(
            String policyId, String policyVersion,
            String matchedPolicyId, String matchedPolicyVersion,
            String reason
    ) {
        this.policyId = Objects.requireNonNull(policyId, "policyId must not be null");
        this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion must not be null");
        this.matchedPolicyId = Objects.requireNonNull(matchedPolicyId, "matchedPolicyId must not be null");
        this.matchedPolicyVersion = Objects.requireNonNull(matchedPolicyVersion, "matchedPolicyVersion must not be null");
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
    }

    /**
     * The id of the pack this run was configured to use, e.g. {@code "apache-2.0"}.
     */
    public String getPolicyId() {
        return policyId;
    }

    /**
     * The version of the pack this run was configured to use.
     */
    public String getPolicyVersion() {
        return policyVersion;
    }

    /**
     * The id of the pack in the {@code extends} lineage that actually
     * defined the matching rule — equal to {@link #getPolicyId()} unless
     * the rule was inherited from an ancestor.
     */
    public String getMatchedPolicyId() {
        return matchedPolicyId;
    }

    /**
     * The version of the pack in the {@code extends} lineage that actually
     * defined the matching rule.
     */
    public String getMatchedPolicyVersion() {
        return matchedPolicyVersion;
    }

    /**
     * The Policy Pack author's own explanation for this decision
     * (requirements-policy-packs.md §7 "Decision Metadata").
     */
    public String getReason() {
        return reason;
    }

    /**
     * Whether the matching rule came from an ancestor pack rather than the
     * configured pack itself.
     */
    public boolean isInherited() {
        return !policyId.equals(matchedPolicyId) || !policyVersion.equals(matchedPolicyVersion);
    }

    @Override
    public String toString() {
        return "RuleAttribution{"
                + "policy=" + policyId + "@" + policyVersion
                + ", matchedPolicy=" + matchedPolicyId + "@" + matchedPolicyVersion
                + ", reason='" + reason + "'"
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RuleAttribution)) {
            return false;
        }
        RuleAttribution that = (RuleAttribution) o;
        return policyId.equals(that.policyId)
                && policyVersion.equals(that.policyVersion)
                && matchedPolicyId.equals(that.matchedPolicyId)
                && matchedPolicyVersion.equals(that.matchedPolicyVersion)
                && reason.equals(that.reason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(policyId, policyVersion, matchedPolicyId, matchedPolicyVersion, reason);
    }
}
