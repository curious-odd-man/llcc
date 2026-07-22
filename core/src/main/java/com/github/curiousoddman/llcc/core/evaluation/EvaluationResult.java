package com.github.curiousoddman.llcc.core.evaluation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Aggregate result of evaluating every dependency in a build against policy
 * (requirements.md Section 6.4, Section 9). Both plugin adapters (Phase 11)
 * translate {@link #getOverallStatus()} into their native failure mechanism
 * ({@code MojoFailureException} for Maven, a failing Gradle task for Gradle).
 *
 * <p>Results are sorted by dependency GAV at construction time so that
 * identical inputs always produce the same ordering, supporting the
 * deterministic/reproducible report output required by requirements.md
 * Section 11 / Section 14.
 */
public final class EvaluationResult {

    private final List<DependencyEvaluationResult> results;
    private final EvaluationStatus                 overallStatus;

    public EvaluationResult(List<DependencyEvaluationResult> results) {
        Objects.requireNonNull(results, "results must not be null");
        List<DependencyEvaluationResult> sorted = new ArrayList<>(results);
        sorted.sort(Comparator.comparing(r -> r.getDependency()
                                               .getCoordinates()
                                               .toGav()));
        this.results = Collections.unmodifiableList(sorted);
        this.overallStatus = sorted.stream()
                                   .map(DependencyEvaluationResult::getStatus)
                                   .max(Comparator.comparingInt(EvaluationStatus::severity))
                                   .orElse(EvaluationStatus.PASS);
    }

    /**
     * Per-dependency results, sorted by GAV for deterministic output.
     */
    public List<DependencyEvaluationResult> getResults() {
        return results;
    }

    /**
     * The most severe {@link EvaluationStatus} across all results, or
     * {@link EvaluationStatus#PASS} if there were no dependencies to
     * evaluate at all.
     */
    public EvaluationStatus getOverallStatus() {
        return overallStatus;
    }

    /**
     * Convenience for plugin adapters (Phase 11): whether the build should
     * be failed, i.e. {@link #getOverallStatus()} is
     * {@link EvaluationStatus#FAIL}.
     */
    public boolean hasFailures() {
        return overallStatus == EvaluationStatus.FAIL;
    }

    public List<DependencyEvaluationResult> getResultsWithStatus(EvaluationStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        List<DependencyEvaluationResult> matching = new ArrayList<>();
        for (DependencyEvaluationResult result : results) {
            if (result.getStatus() == status) {
                matching.add(result);
            }
        }
        return Collections.unmodifiableList(matching);
    }

    @Override
    public String toString() {
        return "EvaluationResult{overallStatus=" + overallStatus + ", results=" + results.size() + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EvaluationResult)) {
            return false;
        }
        EvaluationResult that = (EvaluationResult) o;
        return results.equals(that.results) && overallStatus == that.overallStatus;
    }

    @Override
    public int hashCode() {
        return Objects.hash(results, overallStatus);
    }
}
