package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link PolicyDecisionSource} that wraps a flat {@code core.policy.Policy}
 * (a {@code licenses.yml} file) unchanged — the v1 evaluation path,
 * preserved byte-for-byte behind the new interface (docs/implementation-plan-packs.md
 * Phase 20). {@link #attributionFor} always returns {@link Optional#empty()},
 * since a flat {@code Policy} has no pack lineage to attribute a decision to.
 */
public final class FlatPolicyDecisionSource implements PolicyDecisionSource {

    private final Policy policy;

    public FlatPolicyDecisionSource(Policy policy) {
        this.policy = Objects.requireNonNull(policy, "policy must not be null");
    }

    /**
     * The wrapped policy, for callers that need to get back to it directly.
     */
    public Policy getPolicy() {
        return policy;
    }

    @Override
    public boolean isAllowed(String licenseIdentifier) {
        return policy.isAllowed(licenseIdentifier);
    }

    @Override
    public boolean isDenied(String licenseIdentifier) {
        return policy.isDenied(licenseIdentifier);
    }

    @Override
    public boolean isWarned(String licenseIdentifier) {
        return policy.isWarned(licenseIdentifier);
    }

    @Override
    public UnknownLicenseAction unknownAction() {
        return policy.getUnknownAction();
    }

    @Override
    public Optional<String> resolveAlias(String rawLicenseName) {
        return policy.resolveAlias(rawLicenseName);
    }

    @Override
    public Map<String, OverrideConfig> overrides() {
        return policy.getOverrides();
    }

    @Override
    public Optional<RuleAttribution> attributionFor(String licenseIdentifier) {
        return Optional.empty();
    }

    @Override
    public PolicyDecisionSource withUnknownAction(UnknownLicenseAction unknownAction) {
        return new FlatPolicyDecisionSource(policy.withUnknownAction(unknownAction));
    }

    @Override
    public String toString() {
        return "FlatPolicyDecisionSource{" + policy + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FlatPolicyDecisionSource)) {
            return false;
        }
        FlatPolicyDecisionSource that = (FlatPolicyDecisionSource) o;
        return policy.equals(that.policy);
    }

    @Override
    public int hashCode() {
        return policy.hashCode();
    }
}
