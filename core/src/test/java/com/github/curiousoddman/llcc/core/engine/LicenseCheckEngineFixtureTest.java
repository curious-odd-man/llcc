package com.github.curiousoddman.llcc.core.engine;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.discovery.DefaultLicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.evaluation.DefaultPolicyEvaluator;
import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.fixtures.FixtureDependencies;
import com.github.curiousoddman.llcc.core.fixtures.FixtureDependency;
import com.github.curiousoddman.llcc.core.fixtures.FixturePolicy;
import com.github.curiousoddman.llcc.core.fixtures.FixtureRepositoryBuilder;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.PolicyLoader;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.report.ReportModelFactory;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test running the full {@link LicenseCheckEngine} — resolution, discovery,
 * evaluation, and every report format — against the shared fixture roster (steps.md Phase 13
 * "Core"), complementing {@code core.fixtures.FixtureRosterTest} (Phase 12), which only exercises
 * discovery + evaluation directly, not the engine or report generation.
 *
 * <p>The Gradle ({@code CheckLicensesTaskFunctionalTest}) and Maven
 * ({@code CheckLicensesMojoFixtureIntegrationTest}) functional tests exercise this exact same
 * engine through their own adapters; this test is the build-tool-agnostic baseline they should
 * both agree with (steps.md Phase 13 "Cross-tool parity").
 */
class LicenseCheckEngineFixtureTest {

    @TempDir
    Path tempDir;

    @Test
    void runningTheFullRosterProducesTheExpectedPerFixtureStatusesAndOverallFail() throws IOException {
        EngineResult result = runEngine(FixtureDependencies.ALL, List.of("json", "xml", "markdown", "html"));

        assertThat(result.hasFailures()).isTrue();
        assertThat(result.getEvaluationResult()
                         .getOverallStatus()).isEqualTo(EvaluationStatus.FAIL);

        for (FixtureDependency fixture : FixtureDependencies.ALL) {
            assertThat(statusOf(result, fixture))
                    .as("status for %s", fixture)
                    .isEqualTo(fixture.getExpectedStatus());
        }
    }

    @Test
    void everyRequestedFormatIsRenderedAndMentionsEveryFixture() throws IOException {
        EngineResult result = runEngine(FixtureDependencies.ALL, List.of("json", "xml", "markdown", "html"));

        assertThat(result.getRenderedReports()
                         .keySet()).containsExactlyInAnyOrder(
                ReportFormat.CONSOLE, ReportFormat.JSON, ReportFormat.XML, ReportFormat.MARKDOWN, ReportFormat.HTML);

        for (Map.Entry<ReportFormat, String> entry : result.getRenderedReports()
                                                           .entrySet()) {
            for (FixtureDependency fixture : FixtureDependencies.ALL) {
                assertThat(entry.getValue())
                        .as("%s report should mention %s", entry.getKey(), fixture)
                        .contains(fixture.getCoordinates()
                                         .getArtifactId());
            }
        }
    }

    @Test
    void excludingTheDeniedFixtureYieldsAnOverallNonFailStatus() throws IOException {
        List<FixtureDependency> withoutDenied = FixtureDependencies.ALL.stream()
                                                                       .filter(f -> f.getExpectedStatus() != EvaluationStatus.FAIL)
                                                                       .collect(Collectors.toList());

        EngineResult result = runEngine(withoutDenied, List.of());

        assertThat(result.hasFailures()).isFalse();
        // WARN_LIB (WARNING) is the most severe status left once GPL_VIA_LICENSE_FILE is excluded.
        assertThat(result.getEvaluationResult()
                         .getOverallStatus()).isEqualTo(EvaluationStatus.WARNING);
    }

    private EngineResult runEngine(List<FixtureDependency> fixtures, List<String> reportFormats) throws IOException {
        Path repositoryRoot = FixtureRepositoryBuilder.build(tempDir, fixtures);

        DependencyResolver resolver = request -> fixtures.stream()
                                                         .map(fixture -> Dependency.builder(fixture.getCoordinates(), DependencyScope.COMPILE)
                                                                                   .build())
                                                         .collect(Collectors.toList());

        Function<Dependency, LicenseDiscoveryContext> contextFactory = dependency -> {
            FixtureDependency fixture = fixtures.stream()
                                                .filter(f -> f.getCoordinates()
                                                              .equals(dependency.getCoordinates()))
                                                .findFirst()
                                                .orElseThrow();
            String baseName = fixture.getCoordinates()
                                     .getArtifactId() + "-" + fixture.getCoordinates()
                                                                     .getVersion();
            Path artifactFile = repositoryRoot
                    .resolve(fixture.getCoordinates()
                                    .getGroupId()
                                    .replace('.', '/'))
                    .resolve(fixture.getCoordinates()
                                    .getArtifactId())
                    .resolve(fixture.getCoordinates()
                                    .getVersion())
                    .resolve(baseName + ".jar");
            return LicenseDiscoveryContext.builder(dependency)
                                          .pomLicenseNames(fixture.getPomLicenseNames())
                                          .manifestAttributes(fixture.getManifestAttributes())
                                          .artifactFile(artifactFile)
                                          .build();
        };

        PolicyLoader fixedPolicyLoader = new PolicyLoader() {
            @Override
            public Policy load(Path policyFile) {
                return FixturePolicy.asPolicy();
            }

            @Override
            public Policy loadFromString(String yamlContent, String sourceDescription) {
                return FixturePolicy.asPolicy();
            }
        };

        LicenseCheckEngine engine = new LicenseCheckEngine(
                resolver, contextFactory, fixedPolicyLoader,
                new DefaultLicenseDiscoveryEngine(), new DefaultPolicyEvaluator(), new ReportModelFactory());

        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(Path.of("licenses.yml")) // ignored by fixedPolicyLoader; just needs to be present
                                                          .reportFormats(reportFormats)
                                                          .build();

        return engine.run(config);
    }

    private static EvaluationStatus statusOf(EngineResult result, FixtureDependency fixture) {
        return result.getEvaluationResult()
                     .getResults()
                     .stream()
                     .filter(r -> r.getDependency()
                                   .getCoordinates()
                                   .equals(fixture.getCoordinates()))
                     .findFirst()
                     .map(DependencyEvaluationResult::getStatus)
                     .orElseThrow();
    }
}
