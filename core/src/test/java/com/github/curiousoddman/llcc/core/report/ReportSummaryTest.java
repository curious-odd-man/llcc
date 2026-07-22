package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportSummaryTest {

    @Test
    void missingStatusesDefaultToZero() {
        Map<EvaluationStatus, Long> counts = new EnumMap<>(EvaluationStatus.class);
        counts.put(EvaluationStatus.FAIL, 2L);

        ReportSummary summary = new ReportSummary(counts, EvaluationStatus.FAIL);

        assertThat(summary.getFailCount()).isEqualTo(2L);
        assertThat(summary.getPassCount()).isZero();
        assertThat(summary.getWarningCount()).isZero();
        assertThat(summary.getUnknownCount()).isZero();
    }

    @Test
    void totalCountSumsAllStatuses() {
        Map<EvaluationStatus, Long> counts = new EnumMap<>(EvaluationStatus.class);
        counts.put(EvaluationStatus.PASS, 3L);
        counts.put(EvaluationStatus.WARNING, 1L);
        counts.put(EvaluationStatus.FAIL, 1L);
        counts.put(EvaluationStatus.UNKNOWN, 1L);

        ReportSummary summary = new ReportSummary(counts, EvaluationStatus.FAIL);

        assertThat(summary.getTotalCount()).isEqualTo(6L);
    }

    @Test
    void hasFailuresReflectsOverallStatus() {
        ReportSummary failing = new ReportSummary(Map.of(), EvaluationStatus.FAIL);
        ReportSummary passing = new ReportSummary(Map.of(), EvaluationStatus.PASS);

        assertThat(failing.hasFailures()).isTrue();
        assertThat(passing.hasFailures()).isFalse();
    }

    @Test
    void equalsAndHashCodeConsiderCountsAndOverallStatus() {
        ReportSummary a = new ReportSummary(Map.of(EvaluationStatus.PASS, 1L), EvaluationStatus.PASS);
        ReportSummary b = new ReportSummary(Map.of(EvaluationStatus.PASS, 1L), EvaluationStatus.PASS);
        ReportSummary c = new ReportSummary(Map.of(EvaluationStatus.PASS, 2L), EvaluationStatus.PASS);

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a).isNotEqualTo(c);
    }
}
