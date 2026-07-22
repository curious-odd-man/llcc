package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.license.License;

import java.util.Objects;
import java.util.Optional;

/**
 * The outcome of evaluating one {@link Dependency} against policy, carrying
 * everything the Phase 10 report generators need to explain the decision
 * (requirements.md Section 7: dependency, version, detected license, source,
 * violated rule, dependency path, reason).
 *
 * <p>Produced by the Phase 4 policy evaluation engine.
 */
public final class DependencyEvaluationResult {

    private final Dependency       dependency;
    private final License          license;
    private final EvaluationStatus status;
    private final String           matchedRule;
    private final String           reason;
    private final RuleAttribution  attribution;

    public DependencyEvaluationResult(
            Dependency dependency,
            License license,
            EvaluationStatus status,
            String matchedRule,
            String reason
    ) {
        this(dependency, license, status, matchedRule, reason, null);
    }

    /**
     * Full constructor, additionally carrying Policy Pack provenance
     * (docs/implementation-plan-packs.md Phase 20). {@code attribution} is
     * {@code null} for every flat-{@code Policy} evaluation — see
     * {@link #getAttribution()}.
     */
    public DependencyEvaluationResult(
            Dependency dependency,
            License license,
            EvaluationStatus status,
            String matchedRule,
            String reason,
            RuleAttribution attribution
    ) {
        this.dependency = Objects.requireNonNull(dependency, "dependency must not be null");
        this.license = license;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.matchedRule = matchedRule;
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
        this.attribution = attribution;
    }

    public Dependency getDependency() {
        return dependency;
    }

    /**
     * The license resolved for this dependency, if discovery found one.
     * Empty when license discovery came back empty and evaluation proceeded
     * straight to {@link EvaluationStatus#UNKNOWN}.
     */
    public Optional<License> getLicense() {
        return Optional.ofNullable(license);
    }

    public EvaluationStatus getStatus() {
        return status;
    }

    /**
     * The policy rule that decided this outcome, e.g. {@code deny:GPL-3.0}
     * or {@code unknown} (requirements.md Section 6.4 precedence:
     * deny &gt; warn &gt; allow &gt; unknown). Empty when no rule applied.
     */
    public Optional<String> getMatchedRule() {
        return Optional.ofNullable(matchedRule);
    }

    /**
     * Human-readable explanation, e.g. {@code "GPL-3.0 is prohibited by
     * organization policy."} (requirements.md Section 7).
     */
    public String getReason() {
        return reason;
    }

    /**
     * Provenance of this decision, if it was made against a Policy Pack
     * (docs/implementation-plan-packs.md Phase 20) — which pack matched,
     * whether it was inherited, and the author's reason text. Always
     * {@link Optional#empty()} for flat-{@code Policy} evaluation.
     */
    public Optional<RuleAttribution> getAttribution() {
        return Optional.ofNullable(attribution);
    }

    @Override
    public String toString() {
        return status + " " + dependency.getCoordinates()
                                        .toGav()
                + (license != null ? " [" + license.getIdentifier() + "]" : " [no license]")
                + " - " + reason;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DependencyEvaluationResult)) {
            return false;
        }
        DependencyEvaluationResult that = (DependencyEvaluationResult) o;
        return dependency.equals(that.dependency)
                && Objects.equals(license, that.license)
                && status == that.status
                && Objects.equals(matchedRule, that.matchedRule)
                && reason.equals(that.reason)
                && Objects.equals(attribution, that.attribution);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dependency, license, status, matchedRule, reason, attribution);
    }
}
