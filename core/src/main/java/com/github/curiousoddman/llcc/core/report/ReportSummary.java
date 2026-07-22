package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Aggregate counts across every {@link ReportEntry} in a {@link ReportModel}
 * (requirements.md Section 9 console output: "1 incompatible license",
 * "1 unknown license").
 *
 * <p>Deliberately holds counts only, not lists of dependencies — {@link ReportModel#getEntries()}
 * already carries the full per-dependency detail, and every Phase 10 generator can filter that
 * list itself (e.g. via {@link ReportModel#getEntriesWithStatus(EvaluationStatus)}) if it needs
 * the underlying entries alongside a count.
 */
public final class ReportSummary {

    private final Map<EvaluationStatus, Long> countsByStatus;
    private final EvaluationStatus            overallStatus;

    public ReportSummary(Map<EvaluationStatus, Long> countsByStatus, EvaluationStatus overallStatus) {
        Objects.requireNonNull(countsByStatus, "countsByStatus must not be null");
        this.overallStatus = Objects.requireNonNull(overallStatus, "overallStatus must not be null");

        EnumMap<EvaluationStatus, Long> normalized = new EnumMap<>(EvaluationStatus.class);
        for (EvaluationStatus status : EvaluationStatus.values()) {
            normalized.put(status, countsByStatus.getOrDefault(status, 0L));
        }
        this.countsByStatus = normalized;
    }

    /**
     * Total number of dependencies evaluated, across every status.
     */
    public long getTotalCount() {
        return countsByStatus.values()
                             .stream()
                             .mapToLong(Long::longValue)
                             .sum();
    }

    public long getCount(EvaluationStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        return countsByStatus.get(status);
    }

    public long getPassCount() {
        return getCount(EvaluationStatus.PASS);
    }

    public long getWarningCount() {
        return getCount(EvaluationStatus.WARNING);
    }

    public long getFailCount() {
        return getCount(EvaluationStatus.FAIL);
    }

    public long getUnknownCount() {
        return getCount(EvaluationStatus.UNKNOWN);
    }

    /**
     * The most severe status across all entries — mirrors
     * {@link EvaluationResult#getOverallStatus()},
     * carried here too so a generator only needs {@link ReportModel} to render a full report.
     */
    public EvaluationStatus getOverallStatus() {
        return overallStatus;
    }

    public boolean hasFailures() {
        return overallStatus == EvaluationStatus.FAIL;
    }

    @Override
    public String toString() {
        return "ReportSummary{overallStatus=" + overallStatus
                + ", pass=" + getPassCount()
                + ", warning=" + getWarningCount()
                + ", fail=" + getFailCount()
                + ", unknown=" + getUnknownCount()
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportSummary)) {
            return false;
        }
        ReportSummary that = (ReportSummary) o;
        return countsByStatus.equals(that.countsByStatus) && overallStatus == that.overallStatus;
    }

    @Override
    public int hashCode() {
        return Objects.hash(countsByStatus, overallStatus);
    }
}
