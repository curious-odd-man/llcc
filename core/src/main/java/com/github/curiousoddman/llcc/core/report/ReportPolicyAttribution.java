package com.github.curiousoddman.llcc.core.report;

import java.util.Objects;

/**
 * Flattened, primitives-only view of {@code core.evaluation.RuleAttribution}
 * for report rendering (requirements-policy-packs.md §14) — same
 * "generator-agnostic, no earlier-pipeline-stage types" rationale as
 * {@link ReportEntry} itself.
 */
public final class ReportPolicyAttribution {

    private final String policyId;
    private final String policyVersion;
    private final String matchedPolicyId;
    private final String matchedPolicyVersion;

    public ReportPolicyAttribution(String policyId, String policyVersion, String matchedPolicyId, String matchedPolicyVersion) {
        this.policyId = Objects.requireNonNull(policyId, "policyId must not be null");
        this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion must not be null");
        this.matchedPolicyId = Objects.requireNonNull(matchedPolicyId, "matchedPolicyId must not be null");
        this.matchedPolicyVersion = Objects.requireNonNull(matchedPolicyVersion, "matchedPolicyVersion must not be null");
    }

    public String getPolicyId() {
        return policyId;
    }

    public String getPolicyVersion() {
        return policyVersion;
    }

    /**
     * Which pack in the configured pack's {@code extends} lineage actually
     * defined the matching rule; equal to {@link #getPolicyId()} unless the
     * rule was inherited.
     */
    public String getMatchedPolicyId() {
        return matchedPolicyId;
    }

    public String getMatchedPolicyVersion() {
        return matchedPolicyVersion;
    }

    /**
     * Whether the matching rule was inherited from an ancestor pack rather
     * than defined by the configured pack itself — the "inherited policy"
     * field from requirements-policy-packs.md §14.
     */
    public boolean isInherited() {
        return !policyId.equals(matchedPolicyId) || !policyVersion.equals(matchedPolicyVersion);
    }

    @Override
    public String toString() {
        return "ReportPolicyAttribution{"
                + "policy=" + policyId + "@" + policyVersion
                + ", matchedPolicy=" + matchedPolicyId + "@" + matchedPolicyVersion
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportPolicyAttribution)) {
            return false;
        }
        ReportPolicyAttribution that = (ReportPolicyAttribution) o;
        return policyId.equals(that.policyId)
                && policyVersion.equals(that.policyVersion)
                && matchedPolicyId.equals(that.matchedPolicyId)
                && matchedPolicyVersion.equals(that.matchedPolicyVersion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(policyId, policyVersion, matchedPolicyId, matchedPolicyVersion);
    }
}
