package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultRemediationAdvisorTest {

    private final DefaultRemediationAdvisor advisor = new DefaultRemediationAdvisor();

    private static Dependency dependency() {
        return Dependency.builder(
                                 new DependencyCoordinates("org.foo", "bar", "1.2.3"), DependencyScope.COMPILE
                         )
                         .build();
    }

    @Test
    void passingEntryHasNoSuggestions() {
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency(), new License("Apache-2.0", LicenseSource.MAVEN_POM),
                EvaluationStatus.PASS, "allow:Apache-2.0", "Apache-2.0 is approved by organization policy.");

        assertThat(advisor.suggest(result)).isEmpty();
    }

    @Test
    void failingEntrySuggestsReplacementAndOverride() {
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency(), new License("GPL-3.0", LicenseSource.MAVEN_POM),
                EvaluationStatus.FAIL, "deny:GPL-3.0", "GPL-3.0 is prohibited by organization policy.");

        assertThat(advisor.suggest(result))
                .contains("replace dependency")
                .anyMatch(s -> s.contains("override"));
    }

    @Test
    void unknownEntrySuggestsInvestigatingLicense() {
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency(), null, EvaluationStatus.UNKNOWN, null,
                "No license could be determined for this dependency.");

        assertThat(advisor.suggest(result))
                .anyMatch(s -> s.toLowerCase()
                                .contains("license"));
    }

    @Test
    void warningEntrySuggestsReviewingPolicy() {
        DependencyEvaluationResult result = new DependencyEvaluationResult(
                dependency(), new License("MPL-2.0", LicenseSource.MAVEN_POM),
                EvaluationStatus.WARNING, "warn:MPL-2.0", "MPL-2.0 requires review; flagged by organization policy.");

        assertThat(advisor.suggest(result)).isNotEmpty();
    }
}
