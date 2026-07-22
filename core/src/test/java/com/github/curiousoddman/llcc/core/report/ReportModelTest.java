package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportModelTest {

    private static ReportEntry entryFor(String artifactId, EvaluationStatus status) {
        return ReportEntry.builder(
                                  new DependencyCoordinates("com.example", artifactId, "1.0.0"),
                                  DependencyScope.COMPILE, status)
                          .reason("because reasons")
                          .build();
    }

    @Test
    void entriesAreSortedByGavRegardlessOfInputOrder() {
        ReportEntry   zebra   = entryFor("zebra-lib", EvaluationStatus.PASS);
        ReportEntry   alpha   = entryFor("alpha-lib", EvaluationStatus.PASS);
        ReportSummary summary = new ReportSummary(Map.of(EvaluationStatus.PASS, 2L), EvaluationStatus.PASS);

        ReportModel model = new ReportModel(summary, List.of(zebra, alpha));

        assertThat(model.getEntries())
                .extracting(e -> e.getCoordinates()
                                  .toGav())
                .containsExactly("com.example:alpha-lib:1.0.0", "com.example:zebra-lib:1.0.0");
    }

    @Test
    void entriesListIsUnmodifiable() {
        ReportModel model = new ReportModel(
                new ReportSummary(Map.of(), EvaluationStatus.PASS), List.of(entryFor("a", EvaluationStatus.PASS)));

        assertThatThrownBy(() -> model.getEntries()
                                      .add(entryFor("b", EvaluationStatus.PASS)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void getEntriesWithStatusFiltersCorrectly() {
        ReportEntry pass = entryFor("a", EvaluationStatus.PASS);
        ReportEntry fail = entryFor("b", EvaluationStatus.FAIL);
        ReportModel model = new ReportModel(
                new ReportSummary(Map.of(), EvaluationStatus.FAIL), List.of(pass, fail));

        assertThat(model.getEntriesWithStatus(EvaluationStatus.FAIL)).containsExactly(fail);
        assertThat(model.getEntriesWithStatus(EvaluationStatus.WARNING)).isEmpty();
    }

    @Test
    void equalsAndHashCodeConsiderSummaryAndEntries() {
        ReportSummary summary = new ReportSummary(Map.of(), EvaluationStatus.PASS);
        ReportModel   a       = new ReportModel(summary, List.of(entryFor("a", EvaluationStatus.PASS)));
        ReportModel   b       = new ReportModel(summary, List.of(entryFor("a", EvaluationStatus.PASS)));
        ReportModel   c       = new ReportModel(summary, List.of(entryFor("b", EvaluationStatus.PASS)));

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a).isNotEqualTo(c);
    }
}
