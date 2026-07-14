package com.github.curiousoddman.llc.core.evaluation;

import com.github.curiousoddman.llc.core.config.OverrideConfig;
import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.license.License;
import com.github.curiousoddman.llc.core.license.LicenseSource;
import com.github.curiousoddman.llc.core.policy.Policy;
import com.github.curiousoddman.llc.core.policy.UnknownLicenseAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Default {@link PolicyEvaluator} (steps.md Phase 4): allow/deny/warn/unknown
 * handling, override short-circuiting, and result aggregation, following the
 * evaluation order documented on {@link PolicyEvaluator}.
 */
public final class DefaultPolicyEvaluator implements PolicyEvaluator {

    private static final String NO_LICENSE_REASON = "No license could be determined for this dependency.";

    @Override
    public DependencyEvaluationResult evaluate(Dependency dependency, Optional<License> discoveredLicense, Policy policy) {
        Objects.requireNonNull(dependency, "dependency must not be null");
        Objects.requireNonNull(discoveredLicense, "discoveredLicense must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        String ga = dependency.getCoordinates().toGa();
        OverrideConfig override = policy.getOverrides().get(ga);

        if (override != null && override.isIgnore()) {
            return ignoredResult(dependency, discoveredLicense.orElse(null), ga);
        }

        Optional<String> overrideLicenseId = override != null ? override.getLicense() : Optional.empty();

        License effectiveLicense;
        String notePrefix;
        if (overrideLicenseId.isPresent()) {
            effectiveLicense = new License(overrideLicenseId.get(), LicenseSource.MANUAL_OVERRIDE);
            notePrefix = overrideNote(overrideLicenseId.get(), discoveredLicense);
        } else {
            effectiveLicense = discoveredLicense.orElse(null);
            notePrefix = "";
        }

        if (effectiveLicense == null) {
            return unmatched(dependency, null, policy, notePrefix, NO_LICENSE_REASON);
        }

        return matchAgainstPolicy(dependency, effectiveLicense, policy, notePrefix);
    }

    @Override
    public EvaluationResult evaluateAll(
            List<Dependency> dependencies,
            Function<Dependency, Optional<License>> licenseResolver,
            Policy policy
    ) {
        Objects.requireNonNull(dependencies, "dependencies must not be null");
        Objects.requireNonNull(licenseResolver, "licenseResolver must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        List<DependencyEvaluationResult> results = new ArrayList<>(dependencies.size());
        for (Dependency dependency : dependencies) {
            Optional<License> discovered = licenseResolver.apply(dependency);
            if (discovered == null) {
                throw new NullPointerException(
                        "licenseResolver returned null for " + dependency.getCoordinates().toGav()
                                + "; expected Optional.empty() when no license is found");
            }
            results.add(evaluate(dependency, discovered, policy));
        }
        return new EvaluationResult(results);
    }

    private DependencyEvaluationResult ignoredResult(Dependency dependency, License discoveredLicense, String ga) {
        return new DependencyEvaluationResult(
                dependency,
                discoveredLicense,
                EvaluationStatus.PASS,
                "override",
                "Dependency '" + ga + "' is ignored via a policy override; not evaluated against license policy."
        );
    }

    private String overrideNote(String overrideLicenseId, Optional<License> discoveredLicense) {
        if (discoveredLicense.isPresent()) {
            License original = discoveredLicense.get();
            return "License overridden to '" + overrideLicenseId + "' by policy (originally detected as '"
                    + original.getIdentifier() + "' via " + original.getSource() + "). ";
        }
        return "License overridden to '" + overrideLicenseId + "' by policy (no license was otherwise detected). ";
    }

    private DependencyEvaluationResult matchAgainstPolicy(
            Dependency dependency, License effectiveLicense, Policy policy, String notePrefix
    ) {
        String identifier = effectiveLicense.getIdentifier();

        if (policy.isDenied(identifier)) {
            return new DependencyEvaluationResult(
                    dependency, effectiveLicense, EvaluationStatus.FAIL, "deny:" + identifier,
                    notePrefix + identifier + " is prohibited by organization policy.");
        }
        if (policy.isWarned(identifier)) {
            return new DependencyEvaluationResult(
                    dependency, effectiveLicense, EvaluationStatus.WARNING, "warn:" + identifier,
                    notePrefix + identifier + " requires review; flagged by organization policy.");
        }
        if (policy.isAllowed(identifier)) {
            return new DependencyEvaluationResult(
                    dependency, effectiveLicense, EvaluationStatus.PASS, "allow:" + identifier,
                    notePrefix + identifier + " is approved by organization policy.");
        }

        return unmatched(dependency, effectiveLicense, policy, notePrefix,
                identifier + " does not match any allow, deny, or warn rule in the policy.");
    }

    private DependencyEvaluationResult unmatched(
            Dependency dependency, License effectiveLicense, Policy policy, String notePrefix, String baseReason
    ) {
        UnknownLicenseAction action = policy.getUnknownAction();
        EvaluationStatus status;
        String actionExplanation;
        switch (action) {
            case FAIL:
                status = EvaluationStatus.FAIL;
                actionExplanation = " Unmatched licenses are configured to fail the build ('unknown: fail').";
                break;
            case WARN:
                status = EvaluationStatus.WARNING;
                actionExplanation = " Unmatched licenses are configured to warn ('unknown: warn').";
                break;
            case ALLOW:
                status = EvaluationStatus.PASS;
                actionExplanation = " Unmatched licenses are configured to be allowed ('unknown: allow').";
                break;
            case UNKNOWN:
            default:
                status = EvaluationStatus.UNKNOWN;
                actionExplanation = "";
                break;
        }
        return new DependencyEvaluationResult(
                dependency, effectiveLicense, status, "unknown", notePrefix + baseReason + actionExplanation);
    }
}
