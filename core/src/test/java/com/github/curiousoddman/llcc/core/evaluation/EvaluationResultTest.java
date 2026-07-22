package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationResultTest {

    private static DependencyEvaluationResult resultFor(String artifactId, EvaluationStatus status) {
        Dependency dependency = Dependency.builder(
                                                  new DependencyCoordinates("com.example", artifactId, "1.0.0"),
                                                  DependencyScope.COMPILE
                                          )
                                          .build();
        License license = new License("Apache-2.0", LicenseSource.MAVEN_POM);
        return new DependencyEvaluationResult(dependency, license, status, null, "because reasons");
    }

    @Test
    void emptyResultListYieldsPassOverallStatus() {
        EvaluationResult result = new EvaluationResult(List.of());

        assertThat(result.getOverallStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(result.hasFailures()).isFalse();
    }

    @ParameterizedTest
    @MethodSource("severityCases")
    void overallStatusIsMostSevereStatusPresent(List<EvaluationStatus> statuses, EvaluationStatus expectedOverall) {
        List<DependencyEvaluationResult> results = new java.util.ArrayList<>();
        int                              i       = 0;
        for (EvaluationStatus status : statuses) {
            results.add(resultFor("artifact-" + (i++), status));
        }

        EvaluationResult result = new EvaluationResult(results);

        assertThat(result.getOverallStatus()).isEqualTo(expectedOverall);
        assertThat(result.hasFailures()).isEqualTo(expectedOverall == EvaluationStatus.FAIL);
    }

    static Stream<Arguments> severityCases() {
        return Stream.of(
                Arguments.of(List.of(EvaluationStatus.PASS, EvaluationStatus.PASS), EvaluationStatus.PASS),
                Arguments.of(List.of(EvaluationStatus.PASS, EvaluationStatus.UNKNOWN), EvaluationStatus.UNKNOWN),
                Arguments.of(List.of(EvaluationStatus.UNKNOWN, EvaluationStatus.WARNING), EvaluationStatus.WARNING),
                Arguments.of(List.of(EvaluationStatus.WARNING, EvaluationStatus.FAIL), EvaluationStatus.FAIL),
                Arguments.of(List.of(EvaluationStatus.FAIL, EvaluationStatus.PASS, EvaluationStatus.WARNING), EvaluationStatus.FAIL)
        );
    }

    @Test
    void resultsAreSortedByGavForDeterministicOutput() {
        DependencyEvaluationResult zebra = resultFor("zebra-lib", EvaluationStatus.PASS);
        DependencyEvaluationResult alpha = resultFor("alpha-lib", EvaluationStatus.PASS);

        EvaluationResult result = new EvaluationResult(List.of(zebra, alpha));

        assertThat(result.getResults())
                .extracting(r -> r.getDependency()
                                  .getCoordinates()
                                  .toGav())
                .containsExactly("com.example:alpha-lib:1.0.0", "com.example:zebra-lib:1.0.0");
    }

    @Test
    void getResultsWithStatusFiltersCorrectly() {
        DependencyEvaluationResult pass = resultFor("a", EvaluationStatus.PASS);
        DependencyEvaluationResult fail = resultFor("b", EvaluationStatus.FAIL);

        EvaluationResult result = new EvaluationResult(List.of(pass, fail));

        assertThat(result.getResultsWithStatus(EvaluationStatus.FAIL)).containsExactly(fail);
        assertThat(result.getResultsWithStatus(EvaluationStatus.WARNING)).isEmpty();
    }

    @Test
    void resultsListIsUnmodifiable() {
        EvaluationResult result = new EvaluationResult(List.of(resultFor("a", EvaluationStatus.PASS)));

        assertThatThrownBy(() -> result.getResults()
                                       .add(resultFor("b", EvaluationStatus.PASS)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void dependencyEvaluationResultExposesLicenseAndMatchedRule() {
        Dependency dependency = Dependency.builder(
                                                  new DependencyCoordinates("org.foo", "bar", "1.2.3"), DependencyScope.COMPILE
                                          )
                                          .build();
        License license = new License("GPL-3.0", LicenseSource.MAVEN_POM);

        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, license, EvaluationStatus.FAIL, "deny:GPL-3.0",
                "GPL-3.0 is prohibited by organization policy."
        );

        assertThat(result.getLicense()).contains(license);
        assertThat(result.getMatchedRule()).contains("deny:GPL-3.0");
        assertThat(result.getReason()).isEqualTo("GPL-3.0 is prohibited by organization policy.");
    }

    @Test
    void dependencyEvaluationResultAllowsMissingLicenseAndRule() {
        Dependency dependency = Dependency.builder(
                                                  new DependencyCoordinates("org.foo", "bar", "1.2.3"), DependencyScope.COMPILE
                                          )
                                          .build();

        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, null, EvaluationStatus.UNKNOWN, null, "No license could be determined."
        );

        assertThat(result.getLicense()).isEmpty();
        assertThat(result.getMatchedRule()).isEmpty();
    }
}
