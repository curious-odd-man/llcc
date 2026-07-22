package com.github.curiousoddman.llcc.core.engine;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.discovery.DefaultLicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.evaluation.DefaultPolicyEvaluator;
import com.github.curiousoddman.llcc.core.fixtures.FixtureDependencies;
import com.github.curiousoddman.llcc.core.fixtures.FixtureDependency;
import com.github.curiousoddman.llcc.core.fixtures.FixturePolicy;
import com.github.curiousoddman.llcc.core.fixtures.FixtureRepositoryBuilder;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.PolicyLoader;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.report.ReportModel;
import com.github.curiousoddman.llcc.core.report.ReportModelFactory;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies requirements.md Section 14 "Deterministic results" / Section 16 Guiding Principle 4
 * "identical inputs produce identical results" (steps.md Phase 14 "Deterministic output"):
 * running the full engine against the same dependency set, in two different orders, must produce
 * byte-identical reports in every format — not just the same statuses, but the exact same text.
 *
 * <p>{@link ReportModel} already sorts its entries by
 * GAV regardless of input order (Phase 9), and every generator renders from that sorted model
 * (Phase 10); this test is the end-to-end confirmation that the whole pipeline actually delivers
 * on that guarantee, not just the individual pieces in isolation.
 */
class DeterminismTest {

    @TempDir
    Path tempDir;

    @Test
    void shufflingDependencyResolutionOrderDoesNotChangeAnyRenderedReport() throws IOException {
        List<FixtureDependency> fixtures       = FixtureDependencies.ALL;
        Path                    repositoryRoot = FixtureRepositoryBuilder.build(tempDir, fixtures);

        List<FixtureDependency> forwardOrder  = new ArrayList<>(fixtures);
        List<FixtureDependency> reversedOrder = new ArrayList<>(fixtures);
        Collections.reverse(reversedOrder);

        EngineResult first  = runEngine(repositoryRoot, forwardOrder);
        EngineResult second = runEngine(repositoryRoot, reversedOrder);

        assertThat(first.getRenderedReports()
                        .keySet()).isEqualTo(second.getRenderedReports()
                                                   .keySet());
        for (ReportFormat format : first.getRenderedReports()
                                        .keySet()) {
            assertThat(first.getRenderedReport(format))
                    .as("%s report should be identical regardless of resolution order", format)
                    .isEqualTo(second.getRenderedReport(format));
        }
    }

    @Test
    void runningTheSameInputTwiceInARowIsFullyIdempotent() throws IOException {
        List<FixtureDependency> fixtures       = FixtureDependencies.ALL;
        Path                    repositoryRoot = FixtureRepositoryBuilder.build(tempDir, fixtures);

        EngineResult first  = runEngine(repositoryRoot, fixtures);
        EngineResult second = runEngine(repositoryRoot, fixtures);

        assertThat(first.getRenderedReports()).isEqualTo(second.getRenderedReports());
        assertThat(first.getReportModel()).isEqualTo(second.getReportModel());
    }

    private EngineResult runEngine(Path repositoryRoot, List<FixtureDependency> orderedFixtures) {
        DependencyResolver resolver = request -> orderedFixtures.stream()
                                                                .map(fixture -> Dependency.builder(fixture.getCoordinates(), DependencyScope.COMPILE)
                                                                                          .build())
                                                                .collect(Collectors.toList());

        Function<Dependency, LicenseDiscoveryContext> contextFactory = dependency -> {
            FixtureDependency fixture = orderedFixtures.stream()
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
                                                          .reportFormats(List.of("json", "xml", "markdown", "html"))
                                                          .build();

        return engine.run(config);
    }
}
