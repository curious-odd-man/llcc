package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReportModelFactoryTest {

    private static final DependencyCoordinates APP    = new DependencyCoordinates("com.app", "app", "1.0.0");
    private static final DependencyCoordinates SPRING = new DependencyCoordinates("com.spring", "spring", "5.0.0");
    private static final DependencyCoordinates FOO    = new DependencyCoordinates("org.foo", "foo", "1.2.3");

    @Test
    void mapsLicenseDependencyAndRuleFields() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .direct(false)
                                          .path(List.of(APP, SPRING))
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("GPL-3.0", LicenseSource.MAVEN_POM), EvaluationStatus.FAIL,
                "deny:GPL-3.0", "GPL-3.0 is prohibited by organization policy.");

        ReportModel model = ReportModelFactory.createDefault(new EvaluationResult(List.of(result)));

        assertThat(model.getEntries()).hasSize(1);
        ReportEntry entry = model.getEntries()
                                 .get(0);
        assertThat(entry.getCoordinates()).isEqualTo(FOO);
        assertThat(entry.getScope()).isEqualTo(DependencyScope.COMPILE);
        assertThat(entry.isDirect()).isFalse();
        assertThat(entry.getStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(entry.getLicenseIdentifier()).contains("GPL-3.0");
        assertThat(entry.getLicenseSource()).contains(LicenseSource.MAVEN_POM);
        assertThat(entry.getMatchedRule()).contains("deny:GPL-3.0");
        assertThat(entry.getReason()).isEqualTo("GPL-3.0 is prohibited by organization policy.");
    }

    @Test
    void dependencyPathIncludesAncestryAndOwnCoordinatesRootFirst() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .direct(false)
                                          .path(List.of(APP, SPRING))
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, null, EvaluationStatus.UNKNOWN, null, "No license could be determined.");

        ReportModel model = ReportModelFactory.createDefault(new EvaluationResult(List.of(result)));

        assertThat(model.getEntries()
                        .get(0)
                        .getDependencyPath()).containsExactly(APP, SPRING, FOO);
    }

    @Test
    void directDependencyPathIsJustItself() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .direct(true)
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("MIT", LicenseSource.JAR_MANIFEST), EvaluationStatus.PASS,
                "allow:MIT", "MIT is approved by organization policy.");

        ReportModel model = ReportModelFactory.createDefault(new EvaluationResult(List.of(result)));

        assertThat(model.getEntries()
                        .get(0)
                        .getDependencyPath()).containsExactly(FOO);
    }

    @Test
    void missingLicenseLeavesIdentifierAndSourceEmpty() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, null, EvaluationStatus.UNKNOWN, null, "No license could be determined.");

        ReportModel model = ReportModelFactory.createDefault(new EvaluationResult(List.of(result)));

        ReportEntry entry = model.getEntries()
                                 .get(0);
        assertThat(entry.getLicenseIdentifier()).isEmpty();
        assertThat(entry.getLicenseSource()).isEmpty();
    }

    @Test
    void summaryCountsMatchEvaluationResult() {
        Dependency dep1 = Dependency.builder(FOO, DependencyScope.COMPILE)
                                    .build();
        Dependency dep2 = Dependency.builder(APP, DependencyScope.COMPILE)
                                    .build();
        DependencyEvaluationResult failing = new DependencyEvaluationResult(
                dep1, new License("GPL-3.0", LicenseSource.MAVEN_POM), EvaluationStatus.FAIL, "deny:GPL-3.0", "denied");
        DependencyEvaluationResult passing = new DependencyEvaluationResult(
                dep2, new License("MIT", LicenseSource.MAVEN_POM), EvaluationStatus.PASS, "allow:MIT", "allowed");

        ReportModel model = ReportModelFactory.createDefault(new EvaluationResult(List.of(failing, passing)));

        assertThat(model.getSummary()
                        .getFailCount()).isEqualTo(1L);
        assertThat(model.getSummary()
                        .getPassCount()).isEqualTo(1L);
        assertThat(model.getSummary()
                        .getTotalCount()).isEqualTo(2L);
        assertThat(model.getSummary()
                        .getOverallStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(model.getSummary()
                        .hasFailures()).isTrue();
    }

    @Test
    void usesSuppliedRemediationAdvisor() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("GPL-3.0", LicenseSource.MAVEN_POM), EvaluationStatus.FAIL,
                "deny:GPL-3.0", "denied");

        RemediationAdvisor stubAdvisor = r -> List.of("custom suggestion");
        ReportModelFactory factory     = new ReportModelFactory(stubAdvisor);

        ReportModel model = factory.from(new EvaluationResult(List.of(result)));

        assertThat(model.getEntries()
                        .get(0)
                        .getPossibleActions()).containsExactly("custom suggestion");
    }

    @Test
    void emptyEvaluationResultYieldsEmptyModelWithPassSummary() {
        ReportModel model = ReportModelFactory.createDefault(new EvaluationResult(List.of()));

        assertThat(model.getEntries()).isEmpty();
        assertThat(model.getSummary()
                        .getOverallStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(model.getSummary()
                        .getTotalCount()).isZero();
    }
}
