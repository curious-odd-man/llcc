package com.github.curiousoddman.llcc.core.evaluation;

import com.github.curiousoddman.llcc.core.config.OverrideConfig;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultPolicyEvaluatorTest {

    private final DefaultPolicyEvaluator evaluator = new DefaultPolicyEvaluator();

    private static final Policy REQUIREMENTS_EXAMPLE_POLICY = Policy.builder()
                                                                    .projectLicense("Apache-2.0")
                                                                    .allow(List.of("Apache-2.0", "MIT", "BSD-2-Clause", "BSD-3-Clause"))
                                                                    .deny(List.of("GPL-3.0", "AGPL-3.0"))
                                                                    .warn(List.of("LGPL-3.0"))
                                                                    .unknownAction(UnknownLicenseAction.FAIL)
                                                                    .build();

    private static Dependency depOf(String artifactId) {
        return Dependency.builder(
                                 new DependencyCoordinates("com.example", artifactId, "1.0.0"), DependencyScope.COMPILE
                         )
                         .build();
    }

    private static License license(String identifier) {
        return new License(identifier, LicenseSource.MAVEN_POM);
    }

    // --- table-driven precedence tests (prompt1.md §10) -----------------------

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("precedenceCases")
    void evaluatesAllowDenyWarnUnknownPrecedence(String licenseId, EvaluationStatus expectedStatus, String expectedRulePrefix) {
        Dependency                 dependency = depOf("lib");
        DependencyEvaluationResult result     = evaluator.evaluate(dependency, Optional.of(license(licenseId)), REQUIREMENTS_EXAMPLE_POLICY);

        assertThat(result.getStatus()).isEqualTo(expectedStatus);
        assertThat(result.getMatchedRule()).hasValueSatisfying(rule -> assertThat(rule).startsWith(expectedRulePrefix));
    }

    static Stream<Arguments> precedenceCases() {
        return Stream.of(
                Arguments.of("Apache-2.0", EvaluationStatus.PASS, "allow:"),
                Arguments.of("MIT", EvaluationStatus.PASS, "allow:"),
                Arguments.of("GPL-3.0", EvaluationStatus.FAIL, "deny:"),
                Arguments.of("AGPL-3.0", EvaluationStatus.FAIL, "deny:"),
                Arguments.of("LGPL-3.0", EvaluationStatus.WARNING, "warn:"),
                Arguments.of("EPL-2.0", EvaluationStatus.FAIL, "unknown") // unmatched, unknownAction=FAIL
        );
    }

    @Test
    void denyWinsWhenLicenseAppearsInBothDenyAndAllow() {
        Policy conflicting = Policy.builder()
                                   .allow(List.of("GPL-3.0"))
                                   .deny(List.of("GPL-3.0"))
                                   .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("GPL-3.0")), conflicting);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(result.getMatchedRule()).contains("deny:GPL-3.0");
    }

    @Test
    void warnWinsOverAllowWhenLicenseAppearsInBoth() {
        Policy conflicting = Policy.builder()
                                   .allow(List.of("LGPL-3.0"))
                                   .warn(List.of("LGPL-3.0"))
                                   .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("LGPL-3.0")), conflicting);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.WARNING);
        assertThat(result.getMatchedRule()).contains("warn:LGPL-3.0");
    }

    @Test
    void matchingIsCaseInsensitive() {
        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("apache-2.0")), REQUIREMENTS_EXAMPLE_POLICY);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.PASS);
    }

    // --- unknown action variants ---------------------------------------------

    @ParameterizedTest(name = "unknown={0} -> {1}")
    @MethodSource("unknownActionCases")
    void appliesUnknownActionForUnmatchedLicense(UnknownLicenseAction action, EvaluationStatus expectedStatus) {
        Policy policy = Policy.builder()
                              .unknownAction(action)
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("Some-Custom-License")), policy);

        assertThat(result.getStatus()).isEqualTo(expectedStatus);
        assertThat(result.getMatchedRule()).contains("unknown");
    }

    static Stream<Arguments> unknownActionCases() {
        return Stream.of(
                Arguments.of(UnknownLicenseAction.FAIL, EvaluationStatus.FAIL),
                Arguments.of(UnknownLicenseAction.WARN, EvaluationStatus.WARNING),
                Arguments.of(UnknownLicenseAction.ALLOW, EvaluationStatus.PASS),
                Arguments.of(UnknownLicenseAction.UNKNOWN, EvaluationStatus.UNKNOWN)
        );
    }

    @ParameterizedTest(name = "no license, unknown={0} -> {1}")
    @MethodSource("unknownActionCases")
    void appliesUnknownActionWhenNoLicenseDiscoveredAtAll(UnknownLicenseAction action, EvaluationStatus expectedStatus) {
        Policy policy = Policy.builder()
                              .unknownAction(action)
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.empty(), policy);

        assertThat(result.getStatus()).isEqualTo(expectedStatus);
        assertThat(result.getLicense()).isEmpty();
        assertThat(result.getReason()).contains("No license could be determined");
    }

    // --- overrides -------------------------------------------------------------

    @Test
    void ignoreOverrideAlwaysPassesRegardlessOfDenyList() {
        Policy policy = Policy.builder()
                              .deny(List.of("GPL-3.0"))
                              .overrides(Map.of("com.example:lib", OverrideConfig.ignore()))
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("GPL-3.0")), policy);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(result.getMatchedRule()).contains("override");
        assertThat(result.getLicense()).contains(license("GPL-3.0"));
        assertThat(result.getReason()).contains("ignored via a policy override");
    }

    @Test
    void ignoreOverrideWorksEvenWithNoDiscoveredLicense() {
        Policy policy = Policy.builder()
                              .overrides(Map.of("com.example:lib", OverrideConfig.ignore()))
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.empty(), policy);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(result.getLicense()).isEmpty();
    }

    @Test
    void licenseOverrideReplacesDiscoveredLicenseForMatching() {
        // Discovered as GPL-3.0 (denied), but overridden to Apache-2.0 (allowed).
        Policy policy = Policy.builder()
                              .allow(List.of("Apache-2.0"))
                              .deny(List.of("GPL-3.0"))
                              .overrides(Map.of("com.example:lib", OverrideConfig.license("Apache-2.0")))
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("GPL-3.0")), policy);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(result.getMatchedRule()).contains("allow:Apache-2.0");
        assertThat(result.getLicense()).hasValueSatisfying(l -> {
            assertThat(l.getIdentifier()).isEqualTo("Apache-2.0");
            assertThat(l.getSource()).isEqualTo(LicenseSource.MANUAL_OVERRIDE);
        });
        assertThat(result.getReason()).contains("overridden to 'Apache-2.0'")
                                      .contains("originally detected as 'GPL-3.0'");
    }

    @Test
    void licenseOverrideWorksWithNoDiscoveredLicense() {
        Policy policy = Policy.builder()
                              .allow(List.of("Apache-2.0"))
                              .overrides(Map.of("com.example:lib", OverrideConfig.license("Apache-2.0")))
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.empty(), policy);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(result.getReason()).contains("no license was otherwise detected");
    }

    @Test
    void overrideIsMatchedByGroupArtifactNotVersion() {
        Dependency v1 = Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0.0"), DependencyScope.COMPILE)
                                  .build();
        Dependency v2 = Dependency.builder(new DependencyCoordinates("com.example", "lib", "2.0.0"), DependencyScope.COMPILE)
                                  .build();
        Policy policy = Policy.builder()
                              .overrides(Map.of("com.example:lib", OverrideConfig.ignore()))
                              .build();

        assertThat(evaluator.evaluate(v1, Optional.empty(), policy)
                            .getStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(evaluator.evaluate(v2, Optional.empty(), policy)
                            .getStatus()).isEqualTo(EvaluationStatus.PASS);
    }

    @Test
    void unrelatedOverrideDoesNotAffectOtherDependencies() {
        Policy policy = Policy.builder()
                              .deny(List.of("GPL-3.0"))
                              .overrides(Map.of("com.example:other-lib", OverrideConfig.ignore()))
                              .build();

        DependencyEvaluationResult result = evaluator.evaluate(depOf("lib"), Optional.of(license("GPL-3.0")), policy);

        assertThat(result.getStatus()).isEqualTo(EvaluationStatus.FAIL);
    }

    // --- aggregate evaluation -------------------------------------------------

    @Test
    void evaluateAllAggregatesResultsAndOverallStatus() {
        Dependency       pass         = depOf("good-lib");
        Dependency       fail         = depOf("bad-lib");
        List<Dependency> dependencies = List.of(pass, fail);

        Map<Dependency, Optional<License>> licenses = Map.of(
                pass, Optional.of(license("MIT")),
                fail, Optional.of(license("GPL-3.0"))
        );

        EvaluationResult result = evaluator.evaluateAll(dependencies, licenses::get, REQUIREMENTS_EXAMPLE_POLICY);

        assertThat(result.getOverallStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(result.hasFailures()).isTrue();
        assertThat(result.getResults()).hasSize(2);
    }

    @Test
    void evaluateAllWithNoDependenciesYieldsPassingEmptyResult() {
        EvaluationResult result = evaluator.evaluateAll(List.of(), d -> Optional.empty(), REQUIREMENTS_EXAMPLE_POLICY);

        assertThat(result.getOverallStatus()).isEqualTo(EvaluationStatus.PASS);
        assertThat(result.getResults()).isEmpty();
    }

    @Test
    void evaluateAllRejectsNullFromResolver() {
        List<Dependency> dependencies = List.of(depOf("lib"));

        assertThatThrownBy(() -> evaluator.evaluateAll(dependencies, d -> null, REQUIREMENTS_EXAMPLE_POLICY))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Optional.empty()");
    }

    // --- null argument handling ------------------------------------------------

    @Test
    void evaluateRejectsNullArguments() {
        assertThatThrownBy(() -> evaluator.evaluate(null, Optional.empty(), REQUIREMENTS_EXAMPLE_POLICY))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> evaluator.evaluate(depOf("lib"), null, REQUIREMENTS_EXAMPLE_POLICY))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> evaluator.evaluate(depOf("lib"), Optional.empty(), (Policy) null))
                .isInstanceOf(NullPointerException.class);
    }
}
