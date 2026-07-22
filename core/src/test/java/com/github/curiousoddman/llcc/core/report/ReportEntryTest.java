package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReportEntryTest {

    private static final DependencyCoordinates COORDS = new DependencyCoordinates("org.foo", "bar", "1.2.3");

    @Test
    void minimalEntryHasEmptyOptionalsAndDefaults() {
        ReportEntry entry = ReportEntry.builder(COORDS, DependencyScope.COMPILE, EvaluationStatus.UNKNOWN)
                                       .reason("No license could be determined for this dependency.")
                                       .build();

        assertThat(entry.getCoordinates()).isEqualTo(COORDS);
        assertThat(entry.isDirect()).isTrue();
        assertThat(entry.getLicenseIdentifier()).isEmpty();
        assertThat(entry.getLicenseSource()).isEmpty();
        assertThat(entry.getMatchedRule()).isEmpty();
        assertThat(entry.getDependencyPath()).isEmpty();
        assertThat(entry.getPossibleActions()).isEmpty();
    }

    @Test
    void fullyPopulatedEntryExposesEverything() {
        DependencyCoordinates root = new DependencyCoordinates("com.app", "app", "1.0.0");
        DependencyCoordinates mid  = new DependencyCoordinates("com.spring", "spring", "5.0.0");

        ReportEntry entry = ReportEntry.builder(COORDS, DependencyScope.RUNTIME, EvaluationStatus.FAIL)
                                       .direct(false)
                                       .licenseIdentifier("GPL-3.0")
                                       .licenseSource(LicenseSource.MAVEN_POM)
                                       .matchedRule("deny:GPL-3.0")
                                       .reason("GPL-3.0 is prohibited by organization policy.")
                                       .dependencyPath(List.of(root, mid, COORDS))
                                       .possibleActions(List.of("replace dependency", "add approved override"))
                                       .build();

        assertThat(entry.isDirect()).isFalse();
        assertThat(entry.getLicenseIdentifier()).contains("GPL-3.0");
        assertThat(entry.getLicenseSource()).contains(LicenseSource.MAVEN_POM);
        assertThat(entry.getMatchedRule()).contains("deny:GPL-3.0");
        assertThat(entry.getDependencyPath()).containsExactly(root, mid, COORDS);
        assertThat(entry.getPossibleActions()).containsExactly("replace dependency", "add approved override");
    }

    @Test
    void dependencyPathAndPossibleActionsAreImmutable() {
        ReportEntry entry = ReportEntry.builder(COORDS, DependencyScope.COMPILE, EvaluationStatus.PASS)
                                       .reason("ok")
                                       .dependencyPath(List.of(COORDS))
                                       .possibleActions(List.of("do something"))
                                       .build();

        assertThat(entry.getDependencyPath()).isUnmodifiable();
        assertThat(entry.getPossibleActions()).isUnmodifiable();
    }

    @Test
    void equalsAndHashCodeConsiderAllFields() {
        ReportEntry a = ReportEntry.builder(COORDS, DependencyScope.COMPILE, EvaluationStatus.PASS)
                                   .reason("ok")
                                   .build();
        ReportEntry b = ReportEntry.builder(COORDS, DependencyScope.COMPILE, EvaluationStatus.PASS)
                                   .reason("ok")
                                   .build();
        ReportEntry c = ReportEntry.builder(COORDS, DependencyScope.COMPILE, EvaluationStatus.PASS)
                                   .reason("different")
                                   .build();

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a).isNotEqualTo(c);
    }
}
