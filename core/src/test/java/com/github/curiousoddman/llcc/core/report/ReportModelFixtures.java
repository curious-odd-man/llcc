package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.license.LicenseSource;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Shared fixtures for {@link ReportGenerator} tests: one representative {@link ReportModel} with
 * one entry per {@link EvaluationStatus}, including a transitive dependency with a path and a
 * failing entry with remediation suggestions and a reason containing Markdown/HTML-sensitive
 * characters, to exercise escaping.
 */
final class ReportModelFixtures {

    static final DependencyCoordinates APP     = new DependencyCoordinates("com.app", "app", "1.0.0");
    static final DependencyCoordinates SPRING  = new DependencyCoordinates("com.spring", "spring", "5.0.0");
    static final DependencyCoordinates FOO     = new DependencyCoordinates("org.foo", "foo-lib", "1.2.3");
    static final DependencyCoordinates COMMONS = new DependencyCoordinates("org.apache", "commons-lang3", "3.14.0");
    static final DependencyCoordinates SQLITE  = new DependencyCoordinates("org.sqlite", "sqlite-jdbc", "3.45.0");
    static final DependencyCoordinates MPL     = new DependencyCoordinates("org.mpl", "mpl-lib", "1.0.0");

    private ReportModelFixtures() {
    }

    static ReportModel sampleModel() {
        ReportEntry pass = ReportEntry.builder(COMMONS, DependencyScope.COMPILE, EvaluationStatus.PASS)
                                      .licenseIdentifier("Apache-2.0")
                                      .licenseSource(LicenseSource.MAVEN_POM)
                                      .matchedRule("allow:Apache-2.0")
                                      .reason("Apache-2.0 is approved by organization policy.")
                                      .dependencyPath(List.of(COMMONS))
                                      .build();

        ReportEntry warning = ReportEntry.builder(MPL, DependencyScope.COMPILE, EvaluationStatus.WARNING)
                                         .licenseIdentifier("MPL-2.0")
                                         .licenseSource(LicenseSource.JAR_MANIFEST)
                                         .matchedRule("warn:MPL-2.0")
                                         .reason("MPL-2.0 requires review; flagged by \"organization\" policy | see docs.")
                                         .dependencyPath(List.of(MPL))
                                         .possibleActions(List.of("review this license against your organization's policy"))
                                         .build();

        ReportEntry unknown = ReportEntry.builder(SQLITE, DependencyScope.RUNTIME, EvaluationStatus.UNKNOWN)
                                         .reason("No license could be determined for this dependency.")
                                         .dependencyPath(List.of(SQLITE))
                                         .possibleActions(List.of("investigate the dependency's actual license", "add a manual override"))
                                         .build();

        ReportEntry fail = ReportEntry.builder(FOO, DependencyScope.RUNTIME, EvaluationStatus.FAIL)
                                      .direct(false)
                                      .licenseIdentifier("GPL-3.0")
                                      .licenseSource(LicenseSource.MAVEN_POM)
                                      .matchedRule("deny:GPL-3.0")
                                      .reason("GPL-3.0 is prohibited by organization policy.")
                                      .dependencyPath(List.of(APP, SPRING, FOO))
                                      .possibleActions(List.of("replace dependency", "add an approved override if this usage has been cleared"))
                                      .build();

        Map<EvaluationStatus, Long> counts = new EnumMap<>(EvaluationStatus.class);
        counts.put(EvaluationStatus.PASS, 1L);
        counts.put(EvaluationStatus.WARNING, 1L);
        counts.put(EvaluationStatus.UNKNOWN, 1L);
        counts.put(EvaluationStatus.FAIL, 1L);
        ReportSummary summary = new ReportSummary(counts, EvaluationStatus.FAIL);

        return new ReportModel(summary, List.of(pass, warning, unknown, fail));
    }

    static ReportModel emptyModel() {
        return new ReportModel(new ReportSummary(Map.of(), EvaluationStatus.PASS), List.of());
    }
}
