package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A single, stable row of everything a Phase 10 report generator needs to render one dependency
 * (requirements.md Section 7 "Error Reporting": offending dependency, version, detected license,
 * source of license information, violated rule, dependency path, suggested remediation).
 *
 * <p>This is a flattened, generator-agnostic view over a
 * {@link DependencyEvaluationResult} — deliberately
 * exposing only primitives, enums, and strings (no {@code core.discovery}/{@code core.policy}
 * types) so every format (console/JSON/XML/Markdown/HTML) renders from the exact same shape and
 * none of them needs to reach back into earlier pipeline stages.
 *
 * <p>{@link #getDependencyPath()} is root-first and includes this entry's own coordinates as the
 * last element (e.g. {@code [app, spring, foo]} for {@code foo} in {@code app -> spring -> foo}),
 * matching the "Dependency Path" example in requirements.md Section 7 directly — generators only
 * need to join/indent it, not reconstruct it.
 */
public final class ReportEntry {

    private final DependencyCoordinates       coordinates;
    private final DependencyScope             scope;
    private final boolean                     direct;
    private final EvaluationStatus            status;
    private final String                      licenseIdentifier;
    private final LicenseSource               licenseSource;
    private final String                      matchedRule;
    private final String                      reason;
    private final List<DependencyCoordinates> dependencyPath;
    private final List<String>                possibleActions;
    private final ReportPolicyAttribution     policyAttribution;

    private ReportEntry(Builder builder) {
        this.coordinates = Objects.requireNonNull(builder.coordinates, "coordinates must not be null");
        this.scope = Objects.requireNonNull(builder.scope, "scope must not be null");
        this.direct = builder.direct;
        this.status = Objects.requireNonNull(builder.status, "status must not be null");
        this.licenseIdentifier = builder.licenseIdentifier;
        this.licenseSource = builder.licenseSource;
        this.matchedRule = builder.matchedRule;
        this.reason = Objects.requireNonNull(builder.reason, "reason must not be null");
        this.dependencyPath = List.copyOf(builder.dependencyPath);
        this.possibleActions = List.copyOf(builder.possibleActions);
        this.policyAttribution = builder.policyAttribution;
    }

    public DependencyCoordinates getCoordinates() {
        return coordinates;
    }

    public DependencyScope getScope() {
        return scope;
    }

    public boolean isDirect() {
        return direct;
    }

    public EvaluationStatus getStatus() {
        return status;
    }

    /**
     * The resolved SPDX identifier/expression or custom license name, if any was found or applied
     * (empty for {@link EvaluationStatus#UNKNOWN} entries with no license at all).
     */
    public Optional<String> getLicenseIdentifier() {
        return Optional.ofNullable(licenseIdentifier);
    }

    /**
     * Where {@link #getLicenseIdentifier()} came from (requirements.md Section 7 "source of
     * license information"), empty under the same conditions as {@link #getLicenseIdentifier()}.
     */
    public Optional<LicenseSource> getLicenseSource() {
        return Optional.ofNullable(licenseSource);
    }

    /**
     * The policy rule that decided this entry's status, e.g. {@code deny:GPL-3.0}
     * (requirements.md Section 7 "violated rule"). Empty when no rule applied.
     */
    public Optional<String> getMatchedRule() {
        return Optional.ofNullable(matchedRule);
    }

    public String getReason() {
        return reason;
    }

    /**
     * Root-first ancestry ending with this entry's own coordinates. A single-element list means
     * this is a direct dependency of the project itself.
     */
    public List<DependencyCoordinates> getDependencyPath() {
        return dependencyPath;
    }

    /**
     * Human-readable remediation suggestions (requirements.md Section 7 "Possible Actions"),
     * e.g. {@code "upgrade to 2.x"}, {@code "replace dependency"}, {@code "add approved override"}.
     * Empty for entries that passed cleanly and need no action.
     */
    public List<String> getPossibleActions() {
        return possibleActions;
    }

    /**
     * Policy Pack provenance for this entry's decision, if it was made
     * against a Policy Pack (docs/implementation-plan-packs.md Phase 20).
     * Always empty for flat-{@code licenses.yml} evaluation.
     */
    public Optional<ReportPolicyAttribution> getPolicyAttribution() {
        return Optional.ofNullable(policyAttribution);
    }

    public static Builder builder(DependencyCoordinates coordinates, DependencyScope scope, EvaluationStatus status) {
        return new Builder(coordinates, scope, status);
    }

    @Override
    public String toString() {
        return status + " " + coordinates.toGav()
                + (licenseIdentifier != null ? " [" + licenseIdentifier + "]" : " [no license]")
                + " - " + reason;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportEntry)) {
            return false;
        }
        ReportEntry that = (ReportEntry) o;
        return direct == that.direct
                && coordinates.equals(that.coordinates)
                && scope == that.scope
                && status == that.status
                && Objects.equals(licenseIdentifier, that.licenseIdentifier)
                && licenseSource == that.licenseSource
                && Objects.equals(matchedRule, that.matchedRule)
                && reason.equals(that.reason)
                && dependencyPath.equals(that.dependencyPath)
                && possibleActions.equals(that.possibleActions)
                && Objects.equals(policyAttribution, that.policyAttribution);
    }

    @Override
    public int hashCode() {
        return Objects.hash(coordinates, scope, direct, status, licenseIdentifier, licenseSource,
                matchedRule, reason, dependencyPath, possibleActions, policyAttribution);
    }

    public static final class Builder {

        private final DependencyCoordinates       coordinates;
        private final DependencyScope             scope;
        private final EvaluationStatus            status;
        private       boolean                     direct          = true;
        private       String                      licenseIdentifier;
        private       LicenseSource               licenseSource;
        private       String                      matchedRule;
        private       String                      reason          = "";
        private       List<DependencyCoordinates> dependencyPath  = List.of();
        private       List<String>                possibleActions = List.of();
        private       ReportPolicyAttribution     policyAttribution;

        private Builder(DependencyCoordinates coordinates, DependencyScope scope, EvaluationStatus status) {
            this.coordinates = coordinates;
            this.scope = scope;
            this.status = status;
        }

        public Builder direct(boolean direct) {
            this.direct = direct;
            return this;
        }

        public Builder licenseIdentifier(String licenseIdentifier) {
            this.licenseIdentifier = licenseIdentifier;
            return this;
        }

        public Builder licenseSource(LicenseSource licenseSource) {
            this.licenseSource = licenseSource;
            return this;
        }

        public Builder matchedRule(String matchedRule) {
            this.matchedRule = matchedRule;
            return this;
        }

        public Builder reason(String reason) {
            this.reason = Objects.requireNonNull(reason, "reason must not be null");
            return this;
        }

        public Builder dependencyPath(List<DependencyCoordinates> dependencyPath) {
            this.dependencyPath = Objects.requireNonNull(dependencyPath, "dependencyPath must not be null");
            return this;
        }

        public Builder possibleActions(List<String> possibleActions) {
            this.possibleActions = Objects.requireNonNull(possibleActions, "possibleActions must not be null");
            return this;
        }

        public Builder policyAttribution(ReportPolicyAttribution policyAttribution) {
            this.policyAttribution = policyAttribution;
            return this;
        }

        public ReportEntry build() {
            return new ReportEntry(this);
        }
    }
}
