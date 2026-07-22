package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConsoleReportGeneratorTest {

    private final ConsoleReportGenerator generator = new ConsoleReportGenerator();

    @Test
    void reportsCorrectFormat() {
        assertThat(generator.getFormat()).isEqualTo(ReportFormat.CONSOLE);
    }

    @Test
    void printsOneLinePerDependencyWithSymbolAndLicense() {
        String output = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(output)
                .contains("commons-lang3")
                .contains("Apache-2.0")
                .contains("mpl-lib")
                .contains("MPL-2.0")
                .contains("sqlite-jdbc")
                .contains("Unknown")
                .contains("foo-lib")
                .contains("GPL-3.0");
    }

    @Test
    void printsBuildFailedWhenOverallStatusIsFail() {
        String output = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(output).contains("Build failed");
        assertThat(output).contains("1 incompatible license");
        assertThat(output).contains("1 unknown license");
        assertThat(output).contains("1 license flagged for review");
    }

    @Test
    void printsBuildPassedWhenNothingFails() {
        String output = generator.generate(ReportModelFixtures.emptyModel());

        assertThat(output).contains("Build passed");
        assertThat(output).doesNotContain("incompatible license");
    }

    @Test
    void printsDetailsSectionOnlyForNonPassingEntries() {
        String output = generator.generate(ReportModelFixtures.sampleModel());

        assertThat(output).contains("Details");
        assertThat(output).contains("org.foo:foo-lib:1.2.3");
        assertThat(output).contains("GPL-3.0 is prohibited by organization policy.");
        assertThat(output).contains("Dependency Path");
        assertThat(output).contains("app");
        assertThat(output).contains("spring");
        assertThat(output).contains("foo-lib");
        assertThat(output).contains("Possible Actions");
        assertThat(output).contains("- replace dependency");
    }

    @Test
    void omitsDetailsSectionWhenEverythingPasses() {
        ReportEntry pass = ReportEntry.builder(
                                              new DependencyCoordinates("g", "a", "1.0"), DependencyScope.COMPILE, EvaluationStatus.PASS)
                                      .reason("ok")
                                      .build();
        ReportModel model = new ReportModel(
                new ReportSummary(Map.of(EvaluationStatus.PASS, 1L), EvaluationStatus.PASS),
                List.of(pass));

        String output = generator.generate(model);

        assertThat(output).doesNotContain("Details");
    }
}
