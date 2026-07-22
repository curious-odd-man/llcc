package com.github.curiousoddman.llcc.core.fixtures;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.discovery.DefaultLicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.discovery.DiscoveryResult;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.evaluation.DefaultPolicyEvaluator;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.PolicyEvaluator;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.policy.Policy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validates {@link FixtureDependencies}/{@link FixturePolicy} against each other and against the
 * real discovery/evaluation pipeline (steps.md Phase 12) — a "does the shared test data actually
 * behave the way its own javadoc claims" check, run once here at the {@code core} level so a
 * broken fixture is caught immediately rather than surfacing confusingly in a Phase 13 Gradle
 * TestKit or Maven harness failure instead.
 */
class FixtureRosterTest {

    private final LicenseDiscoveryEngine discoveryEngine = new DefaultLicenseDiscoveryEngine();
    private final PolicyEvaluator        policyEvaluator = new DefaultPolicyEvaluator();
    private       Policy                 policy;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        policy = FixturePolicy.asPolicy();
    }

    static Stream<FixtureDependency> fixtures() {
        return FixtureDependencies.ALL.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fixtures")
    void fixtureMatchesItsOwnExpectations(FixtureDependency fixture) throws IOException {
        Path repositoryRoot = FixtureRepositoryBuilder.build(tempDir, List.of(fixture));
        Path artifactFile = repositoryRoot
                .resolve(fixture.getCoordinates()
                                .getGroupId()
                                .replace('.', '/'))
                .resolve(fixture.getCoordinates()
                                .getArtifactId())
                .resolve(fixture.getCoordinates()
                                .getVersion())
                .resolve(fixture.getCoordinates()
                                .getArtifactId() + "-" + fixture.getCoordinates()
                                                                .getVersion() + ".jar");

        Dependency dependency = Dependency.builder(fixture.getCoordinates(), DependencyScope.COMPILE)
                                          .build();
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dependency)
                                                                 .pomLicenseNames(fixture.getPomLicenseNames())
                                                                 .manifestAttributes(fixture.getManifestAttributes())
                                                                 .artifactFile(artifactFile)
                                                                 .build();

        DiscoveryResult discoveryResult = discoveryEngine.discover(context, policy);

        assertThat(discoveryResult.isConflicting())
                .as("conflicting-candidates flag for %s", fixture)
                .isEqualTo(fixture.isExpectedConflicting());

        Optional<String> resolvedIdentifier = discoveryResult.getResolvedLicense()
                                                             .map(License::getIdentifier);
        assertThat(resolvedIdentifier)
                .as("resolved license identifier for %s", fixture)
                .isEqualTo(fixture.getExpectedLicenseIdentifier());

        Function<Dependency, Optional<License>> licenseResolver  = dep -> discoveryResult.getResolvedLicense();
        EvaluationResult                        evaluationResult = policyEvaluator.evaluateAll(List.of(dependency), licenseResolver, policy);
        DependencyEvaluationResult              result           = evaluationResult.getResults()
                                                                                   .get(0);

        assertThat(result.getStatus())
                .as("evaluation status for %s", fixture)
                .isEqualTo(fixture.getExpectedStatus());
    }

    @Test
    void rosterHasUniqueCoordinates() {
        long distinctCount = FixtureDependencies.ALL.stream()
                                                    .map(FixtureDependency::getCoordinates)
                                                    .distinct()
                                                    .count();

        assertThat(distinctCount).isEqualTo(FixtureDependencies.ALL.size());
    }

    @Test
    void repositoryBuilderMaterializesEveryFixture() throws IOException {
        Path repositoryRoot = FixtureRepositoryBuilder.build(tempDir);

        for (FixtureDependency fixture : FixtureDependencies.ALL) {
            String baseName = fixture.getCoordinates()
                                     .getArtifactId() + "-" + fixture.getCoordinates()
                                                                     .getVersion();
            Path artifactDir = repositoryRoot
                    .resolve(fixture.getCoordinates()
                                    .getGroupId()
                                    .replace('.', '/'))
                    .resolve(fixture.getCoordinates()
                                    .getArtifactId())
                    .resolve(fixture.getCoordinates()
                                    .getVersion());

            assertThat(artifactDir.resolve(baseName + ".jar")).exists();
            assertThat(artifactDir.resolve(baseName + ".pom")).exists();
        }
    }

    @Test
    void policyYamlParsesToAValidPolicy() {
        assertThat(policy.getAllow()).contains("Apache-2.0", "MIT", "MIT OR Apache-2.0");
        assertThat(policy.getDeny()).contains("GPL-3.0-only");
        assertThat(policy.getWarn()).contains("MPL-2.0");
    }
}
