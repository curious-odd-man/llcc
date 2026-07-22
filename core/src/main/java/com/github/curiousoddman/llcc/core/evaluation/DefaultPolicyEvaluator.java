package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Default {@link PolicyEvaluator} (steps.md Phase 4): allow/deny/warn/unknown
 * handling, override short-circuiting, and result aggregation, following the
 * evaluation order documented on {@link PolicyEvaluator}.
 *
 * <p>Since docs/implementation-plan-packs.md Phase 20, the real
 * implementation is the {@link PolicyDecisionSource}-based overloads; the
 * {@link Policy}-based overloads are thin wrappers that build a
 * {@link FlatPolicyDecisionSource} and delegate — so evaluating against a
 * {@link Policy} is byte-for-byte identical to v1's behavior, and there's
 * only one copy of the actual matching/aggregation logic to maintain.
 */
public final class DefaultPolicyEvaluator implements PolicyEvaluator {

    private static final String NO_LICENSE_REASON = "No license could be determined for this dependency.";

    @Override
    public DependencyEvaluationResult evaluate(Dependency dependency, Optional<License> discoveredLicense, Policy policy) {
        Objects.requireNonNull(policy, "policy must not be null");
        return evaluate(dependency, discoveredLicense, new FlatPolicyDecisionSource(policy));
    }

    @Override
    public EvaluationResult evaluateAll(
            List<Dependency> dependencies,
            Function<Dependency, Optional<License>> licenseResolver,
            Policy policy
    ) {
        Objects.requireNonNull(policy, "policy must not be null");
        return evaluateAll(dependencies, licenseResolver, new FlatPolicyDecisionSource(policy));
    }

    @Override
    public DependencyEvaluationResult evaluate(Dependency dependency, Optional<License> discoveredLicense, PolicyDecisionSource source) {
        Objects.requireNonNull(dependency, "dependency must not be null");
        Objects.requireNonNull(discoveredLicense, "discoveredLicense must not be null");
        Objects.requireNonNull(source, "source must not be null");

        String         ga       = dependency.getCoordinates()
                                            .toGa();
        OverrideConfig override = source.overrides()
                                        .get(ga);

        if (override != null && override.isIgnore()) {
            return ignoredResult(dependency, discoveredLicense.orElse(null), ga);
        }

        Optional<String> overrideLicenseId = override != null ? override.getLicense() : Optional.empty();

        License effectiveLicense;
        String  notePrefix;
        if (overrideLicenseId.isPresent()) {
            effectiveLicense = new License(overrideLicenseId.get(), LicenseSource.MANUAL_OVERRIDE);
            notePrefix = overrideNote(overrideLicenseId.get(), discoveredLicense);
        } else {
            effectiveLicense = discoveredLicense.orElse(null);
            notePrefix = "";
        }

        if (effectiveLicense == null) {
            return unmatched(dependency, null, source, notePrefix, NO_LICENSE_REASON);
        }

        return matchAgainstPolicy(dependency, effectiveLicense, source, notePrefix);
    }

    @Override
    public EvaluationResult evaluateAll(
            List<Dependency> dependencies,
            Function<Dependency, Optional<License>> licenseResolver,
            PolicyDecisionSource source
    ) {
        Objects.requireNonNull(dependencies, "dependencies must not be null");
        Objects.requireNonNull(licenseResolver, "licenseResolver must not be null");
        Objects.requireNonNull(source, "source must not be null");

        List<DependencyEvaluationResult> results = new ArrayList<>(dependencies.size());
        for (Dependency dependency : dependencies) {
            Optional<License> discovered = licenseResolver.apply(dependency);
            if (discovered == null) {
                throw new NullPointerException(
                        "licenseResolver returned null for " + dependency.getCoordinates()
                                                                         .toGav()
                                + "; expected Optional.empty() when no license is found");
            }
            results.add(evaluate(dependency, discovered, source));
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
            Dependency dependency, License effectiveLicense, PolicyDecisionSource source, String notePrefix
    ) {
        String                    identifier  = effectiveLicense.getIdentifier();
        Optional<RuleAttribution> attribution = source.attributionFor(identifier);

        if (source.isDenied(identifier)) {
            return new DependencyEvaluationResult(
                    dependency, effectiveLicense, EvaluationStatus.FAIL, "deny:" + identifier,
                    reasonFor(attribution, notePrefix, identifier + " is prohibited by organization policy."),
                    attribution.orElse(null));
        }
        if (source.isWarned(identifier)) {
            return new DependencyEvaluationResult(
                    dependency, effectiveLicense, EvaluationStatus.WARNING, "warn:" + identifier,
                    reasonFor(attribution, notePrefix, identifier + " requires review; flagged by organization policy."),
                    attribution.orElse(null));
        }
        if (source.isAllowed(identifier)) {
            return new DependencyEvaluationResult(
                    dependency, effectiveLicense, EvaluationStatus.PASS, "allow:" + identifier,
                    reasonFor(attribution, notePrefix, identifier + " is approved by organization policy."),
                    attribution.orElse(null));
        }

        return unmatched(dependency, effectiveLicense, source, notePrefix,
                identifier + " does not match any allow, deny, or warn rule in the policy.");
    }

    /**
     * Prefers a Policy Pack author's own {@code reason} text when the decision has attribution
     * (docs/implementation-plan-packs.md Phase 20 item 2); falls back to the generated explanation
     * otherwise. {@code notePrefix} (an override note, if any) always stays in front either way.
     */
    private String reasonFor(Optional<RuleAttribution> attribution, String notePrefix, String generatedReason) {
        if (attribution.isPresent()) {
            return notePrefix + attribution.get()
                                           .getReason();
        }
        return notePrefix + generatedReason;
    }

    private DependencyEvaluationResult unmatched(
            Dependency dependency, License effectiveLicense, PolicyDecisionSource source, String notePrefix, String baseReason
    ) {
        UnknownLicenseAction action = source.unknownAction();
        EvaluationStatus     status;
        String               actionExplanation;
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

        String                    identifier  = effectiveLicense != null ? effectiveLicense.getIdentifier() : null;
        Optional<RuleAttribution> attribution = identifier != null ? source.attributionFor(identifier) : Optional.empty();
        String reason = attribution.isPresent()
                ? notePrefix + attribution.get()
                                          .getReason()
                : notePrefix + baseReason + actionExplanation;

        return new DependencyEvaluationResult(
                dependency, effectiveLicense, status, "unknown", reason, attribution.orElse(null));
    }
}
