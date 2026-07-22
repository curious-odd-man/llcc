package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.license.License;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Builds the Phase 9 {@link ReportModel} from a Phase 4 {@link EvaluationResult}.
 *
 * <p>This is the one place that translates evaluation-engine types ({@link License},
 * {@link Dependency}, {@link DependencyEvaluationResult}) into the flattened, generator-agnostic
 * {@link ReportEntry}/{@link ReportSummary} shapes that Phase 10 report generators consume — so
 * that translation logic exists exactly once rather than being repeated in every format.
 */
public final class ReportModelFactory {

    private final RemediationAdvisor remediationAdvisor;

    public ReportModelFactory() {
        this(new DefaultRemediationAdvisor());
    }

    public ReportModelFactory(RemediationAdvisor remediationAdvisor) {
        this.remediationAdvisor = Objects.requireNonNull(remediationAdvisor, "remediationAdvisor must not be null");
    }

    /**
     * Convenience for callers that don't need to customize {@link RemediationAdvisor}.
     */
    public static ReportModel createDefault(EvaluationResult evaluationResult) {
        return new ReportModelFactory().from(evaluationResult);
    }

    public ReportModel from(EvaluationResult evaluationResult) {
        return from(evaluationResult, null);
    }

    /**
     * Same as {@link #from(EvaluationResult)}, additionally attaching
     * report-level Policy Pack header info (docs/implementation-plan-packs.md
     * Phase 20). Pass {@code null} for a flat-{@code licenses.yml} run.
     */
    public ReportModel from(EvaluationResult evaluationResult, ReportPolicyPackInfo policyPackInfo) {
        Objects.requireNonNull(evaluationResult, "evaluationResult must not be null");

        List<ReportEntry> entries = evaluationResult.getResults()
                                                    .stream()
                                                    .map(this::toEntry)
                                                    .collect(Collectors.toList());

        ReportSummary summary = toSummary(evaluationResult);

        return new ReportModel(summary, entries, policyPackInfo);
    }

    private ReportEntry toEntry(DependencyEvaluationResult result) {
        Dependency dependency = result.getDependency();

        ReportEntry.Builder builder = ReportEntry.builder(
                                                         dependency.getCoordinates(), dependency.getScope(), result.getStatus())
                                                 .direct(dependency.isDirect())
                                                 .reason(result.getReason())
                                                 .matchedRule(result.getMatchedRule()
                                                                    .orElse(null))
                                                 .dependencyPath(fullPath(dependency))
                                                 .possibleActions(remediationAdvisor.suggest(result));

        result.getLicense()
              .ifPresent(license -> builder
                      .licenseIdentifier(license.getIdentifier())
                      .licenseSource(license.getSource()));

        result.getAttribution()
              .ifPresent(attribution -> builder.policyAttribution(new ReportPolicyAttribution(
                      attribution.getPolicyId(), attribution.getPolicyVersion(),
                      attribution.getMatchedPolicyId(), attribution.getMatchedPolicyVersion())));

        return builder.build();
    }

    private static List<DependencyCoordinates> fullPath(Dependency dependency) {
        List<DependencyCoordinates> path = new ArrayList<>(dependency.getPath());
        path.add(dependency.getCoordinates());
        return path;
    }

    private static ReportSummary toSummary(EvaluationResult evaluationResult) {
        Map<EvaluationStatus, Long> counts = new EnumMap<>(EvaluationStatus.class);
        for (EvaluationStatus status : EvaluationStatus.values()) {
            counts.put(status, (long) evaluationResult.getResultsWithStatus(status)
                                                      .size());
        }
        return new ReportSummary(counts, evaluationResult.getOverallStatus());
    }
}
