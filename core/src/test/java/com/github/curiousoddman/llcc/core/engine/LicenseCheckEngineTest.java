package com.github.curiousoddman.llcc.core.engine;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.config.PackReference;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.discovery.DefaultLicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.evaluation.DefaultPolicyEvaluator;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.PolicyLoadException;
import com.github.curiousoddman.llcc.core.policy.PolicyLoader;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.report.ReportModelFactory;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LicenseCheckEngineTest {

    private static final DependencyCoordinates ALLOWED    = new DependencyCoordinates("org.foo", "allowed-lib", "1.0.0");
    private static final DependencyCoordinates DENIED     = new DependencyCoordinates("org.bar", "denied-lib", "2.0.0");
    private static final DependencyCoordinates UNRESOLVED = new DependencyCoordinates("org.baz", "mystery-lib", "3.0.0");

    private static final Path FAKE_POLICY_PATH = Path.of("licenses.yml");

    @Test
    void runsFullPipelineAndAggregatesStatus() {
        LicenseCheckEngine   engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(result.getEvaluationResult()
                         .getResults()).hasSize(3);
        assertThat(result.getEvaluationResult()
                         .getOverallStatus()).isEqualTo(EvaluationStatus.FAIL);
        assertThat(result.hasFailures()).isTrue();
        assertThat(result.getReportModel()
                         .getEntries()).hasSize(3);
    }

    @Test
    void alwaysRendersConsolePlusRequestedFormats() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .reportFormats(List.of("json", "html"))
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(result.getRenderedReports()
                         .keySet())
                .containsExactlyInAnyOrder(ReportFormat.CONSOLE, ReportFormat.JSON, ReportFormat.HTML);
        assertThat(result.getRenderedReport(ReportFormat.CONSOLE)).isPresent();
        assertThat(result.getRenderedReport(ReportFormat.XML)).isEmpty();
    }

    @Test
    void duplicateOrConsoleEntryInReportFormatsIsNotRenderedTwice() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .reportFormats(List.of("console", "json", "json"))
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(result.getRenderedReports()).hasSize(2);
        assertThat(result.getRenderedReports()
                         .keySet()).containsExactlyInAnyOrder(ReportFormat.CONSOLE, ReportFormat.JSON);
    }

    @Test
    void failOnUnknownForcesUnknownEntriesToFail() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .failOnUnknown(true)
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(statusOf(result, UNRESOLVED)).isEqualTo(EvaluationStatus.FAIL);
    }

    @Test
    void withoutFailOnUnknownLeavesPolicysOwnUnknownActionAlone() {
        LicenseCheckEngine   engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(statusOf(result, UNRESOLVED)).isEqualTo(EvaluationStatus.UNKNOWN);
    }

    @Test
    void throwsConfigurationExceptionWhenPolicyFileMissing() {
        LicenseCheckEngine   engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .build();

        assertThatThrownBy(() -> engine.run(config))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("policyFile");
    }

    @Test
    void throwsConfigurationExceptionForUnknownReportFormat() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .reportFormats(List.of("sarif"))
                                                          .build();

        assertThatThrownBy(() -> engine.run(config))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("sarif");
    }

    @Test
    void propagatesPolicyLoadFailures() {
        PolicyLoader failingLoader = new PolicyLoader() {
            @Override
            public Policy load(Path policyFile) {
                throw new PolicyLoadException("boom");
            }

            @Override
            public Policy loadFromString(String yamlContent, String sourceDescription) {
                throw new UnsupportedOperationException();
            }
        };
        LicenseCheckEngine engine = new LicenseCheckEngine(
                fakeResolver(), LicenseCheckEngineTest::contextFor, failingLoader,
                new DefaultLicenseDiscoveryEngine(), new DefaultPolicyEvaluator(), new ReportModelFactory());

        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .build();

        assertThatThrownBy(() -> engine.run(config)).isInstanceOf(PolicyLoadException.class);
    }

    // --- Policy Pack path (docs/implementation-plan-packs.md Phase 20) ---------------

    @Test
    void runsAgainstABuiltInPolicyPack() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyPack(new PackReference("mit"))
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(result.getReportModel()
                         .getPolicyPackInfo()).isPresent();
        assertThat(result.getReportModel()
                         .getPolicyPackInfo()
                         .get()
                         .getId()).isEqualTo("mit");
        assertThat(statusOf(result, ALLOWED)).isEqualTo(EvaluationStatus.PASS);
        assertThat(statusOf(result, DENIED)).isEqualTo(EvaluationStatus.FAIL);
    }

    @Test
    void policyPackEntriesCarryAttribution() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyPack(new PackReference("mit"))
                                                          .build();

        EngineResult result = engine.run(config);

        var deniedEntry = result.getReportModel()
                                .getEntries()
                                .stream()
                                .filter(e -> e.getCoordinates()
                                              .equals(DENIED))
                                .findFirst()
                                .orElseThrow();
        assertThat(deniedEntry.getPolicyAttribution()).isPresent();
        assertThat(deniedEntry.getPolicyAttribution()
                              .get()
                              .getPolicyId()).isEqualTo("mit");
    }

    @Test
    void rejectsBothPolicyFileAndPolicyPackConfigured() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyFile(FAKE_POLICY_PATH)
                                                          .policyPack(new PackReference("mit"))
                                                          .build();

        assertThatThrownBy(() -> engine.run(config))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("policyFile")
                .hasMessageContaining("policyPack");
    }

    @Test
    void rejectsUnknownPolicyPackId() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyPack(new PackReference("does-not-exist"))
                                                          .build();

        assertThatThrownBy(() -> engine.run(config))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("does-not-exist");
    }

    @Test
    void rejectsUnparseablePolicyPackVersion() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyPack(new PackReference("mit", "not-a-number"))
                                                          .build();

        assertThatThrownBy(() -> engine.run(config))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("not-a-number");
    }

    @Test
    void resolvesAPinnedPolicyPackVersion() {
        LicenseCheckEngine engine = engineWithFixedPolicy();
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyPack(new PackReference("mit", "1"))
                                                          .build();

        EngineResult result = engine.run(config);

        assertThat(result.getReportModel()
                         .getPolicyPackInfo()
                         .get()
                         .getVersion()).isEqualTo("1");
    }

    private static EvaluationStatus statusOf(EngineResult result, DependencyCoordinates coordinates) {
        return result.getEvaluationResult()
                     .getResults()
                     .stream()
                     .filter(r -> r.getDependency()
                                   .getCoordinates()
                                   .equals(coordinates))
                     .findFirst()
                     .orElseThrow()
                     .getStatus();
    }

    private static LicenseCheckEngine engineWithFixedPolicy() {
        return new LicenseCheckEngine(
                fakeResolver(), LicenseCheckEngineTest::contextFor, fixedPolicyLoader(),
                new DefaultLicenseDiscoveryEngine(), new DefaultPolicyEvaluator(), new ReportModelFactory());
    }

    private static DependencyResolver fakeResolver() {
        return request -> List.of(
                Dependency.builder(ALLOWED, DependencyScope.COMPILE)
                          .build(),
                Dependency.builder(DENIED, DependencyScope.COMPILE)
                          .build(),
                Dependency.builder(UNRESOLVED, DependencyScope.COMPILE)
                          .build()
        );
    }

    /**
     * "allowed-lib" carries an Apache-2.0 manifest header, "denied-lib" carries a GPL-3.0 one,
     * and "mystery-lib" has no discoverable license at all, exercising PASS/FAIL/UNKNOWN in one
     * run against {@link #fixedPolicyLoader()}'s policy (allow Apache-2.0, deny GPL-3.0).
     */
    private static LicenseDiscoveryContext contextFor(Dependency dependency) {
        String              artifactId = dependency.getCoordinates()
                                                   .getArtifactId();
        Map<String, String> manifestAttributes;
        if ("allowed-lib".equals(artifactId)) {
            manifestAttributes = Map.of("License", "Apache-2.0");
        } else if ("denied-lib".equals(artifactId)) {
            manifestAttributes = Map.of("License", "GPL-3.0");
        } else {
            manifestAttributes = Map.of();
        }
        return LicenseDiscoveryContext.builder(dependency)
                                      .manifestAttributes(manifestAttributes)
                                      .build();
    }

    private static PolicyLoader fixedPolicyLoader() {
        Policy policy = Policy.builder()
                              .allow(List.of("Apache-2.0"))
                              .deny(List.of("GPL-3.0"))
                              .build();
        return new PolicyLoader() {
            @Override
            public Policy load(Path policyFile) {
                return policy;
            }

            @Override
            public Policy loadFromString(String yamlContent, String sourceDescription) {
                return policy;
            }
        };
    }
}
