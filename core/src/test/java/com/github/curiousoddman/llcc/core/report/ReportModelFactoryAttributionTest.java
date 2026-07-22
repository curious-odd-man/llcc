package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.evaluation.RuleAttribution;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/implementation-plan-packs.md Phase 20 item 4: attribution and
 * report-level policy pack info threaded through additively.
 */
class ReportModelFactoryAttributionTest {

    private static final DependencyCoordinates FOO = new DependencyCoordinates("org.foo", "foo", "1.2.3");

    @Test
    void mapsAttributionOntoTheReportEntry() {
        Dependency      dependency  = Dependency.builder(FOO, DependencyScope.COMPILE)
                                                .build();
        RuleAttribution attribution = new RuleAttribution("apache-2.0", "1", "parent-pack", "1", "Denied by policy.");
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("GPL-3.0", LicenseSource.MAVEN_POM), EvaluationStatus.FAIL,
                "deny:GPL-3.0", "Denied by policy.", attribution);

        ReportModel model = new ReportModelFactory().from(new EvaluationResult(List.of(result)));

        ReportPolicyAttribution mapped = model.getEntries()
                                              .get(0)
                                              .getPolicyAttribution()
                                              .orElseThrow();
        assertThat(mapped.getPolicyId()).isEqualTo("apache-2.0");
        assertThat(mapped.getPolicyVersion()).isEqualTo("1");
        assertThat(mapped.getMatchedPolicyId()).isEqualTo("parent-pack");
        assertThat(mapped.isInherited()).isTrue();
    }

    @Test
    void entryHasNoAttributionWhenTheResultHasNone() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("MIT", LicenseSource.MAVEN_POM), EvaluationStatus.PASS,
                "allow:MIT", "Approved.");

        ReportModel model = new ReportModelFactory().from(new EvaluationResult(List.of(result)));

        assertThat(model.getEntries()
                        .get(0)
                        .getPolicyAttribution()).isEmpty();
    }

    @Test
    void modelCarriesPolicyPackInfoWhenSupplied() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("MIT", LicenseSource.MAVEN_POM), EvaluationStatus.PASS,
                "allow:MIT", "Approved.");
        ReportPolicyPackInfo info = new ReportPolicyPackInfo("apache-2.0", "1", List.of("parent-pack@1", "apache-2.0@1"));

        ReportModel model = new ReportModelFactory().from(new EvaluationResult(List.of(result)), info);

        assertThat(model.getPolicyPackInfo()).contains(info);
    }

    @Test
    void modelHasNoPolicyPackInfoForTheFlatPolicyPath() {
        Dependency dependency = Dependency.builder(FOO, DependencyScope.COMPILE)
                                          .build();
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency, new License("MIT", LicenseSource.MAVEN_POM), EvaluationStatus.PASS,
                "allow:MIT", "Approved.");

        ReportModel model = new ReportModelFactory().from(new EvaluationResult(List.of(result)));

        assertThat(model.getPolicyPackInfo()).isEmpty();
    }
}
