package com.github.curiousoddman.llcc.core.config;

import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LicenseCheckerConfigTest {

    @Test
    void builderDefaultsMatchAnUnconfiguredExtension() {
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .build();

        assertThat(config.getProjectLicense()).isEmpty();
        assertThat(config.getPolicyFile()).isEmpty();
        assertThat(config.getPolicyPack()).isEmpty();
        assertThat(config.getKnowledgePacks()).isEmpty();
        assertThat(config.isFailOnUnknown()).isFalse();
        assertThat(config.getIncludeScopes()).isEmpty();
        assertThat(config.getExcludeScopes()).isEmpty();
        assertThat(config.getReportFormats()).isEmpty();
        assertThat(config.getOverrides()).isEmpty();
    }

    @Test
    void builderCapturesPolicyPackAndKnowledgePacks() {
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .policyPack(new PackReference("apache-2.0", "1"))
                                                          .knowledgePacks(List.of(new PackReference("acme-corp")))
                                                          .build();

        assertThat(config.getPolicyFile()).isEmpty();
        assertThat(config.getPolicyPack()).contains(new PackReference("apache-2.0", "1"));
        assertThat(config.getKnowledgePacks()).containsExactly(new PackReference("acme-corp"));
    }

    @Test
    void builderCapturesFullConfigurationFromRequirementsSection8Example() {
        Path policyFile = Paths.get("licenses.yml");

        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .projectLicense("Apache-2.0")
                                                          .policyFile(policyFile)
                                                          .failOnUnknown(true)
                                                          .includeScopes(List.of(DependencyScope.COMPILE, DependencyScope.RUNTIME))
                                                          .reportFormats(List.of("json", "html"))
                                                          .build();

        assertThat(config.getProjectLicense()).contains("Apache-2.0");
        assertThat(config.getPolicyFile()).contains(policyFile);
        assertThat(config.isFailOnUnknown()).isTrue();
        assertThat(config.getIncludeScopes()).containsExactly(DependencyScope.COMPILE, DependencyScope.RUNTIME);
        assertThat(config.getReportFormats()).containsExactly("json", "html");
    }

    @Test
    void overridesAreKeyedByGroupArtifact() {
        LicenseCheckerConfig config = LicenseCheckerConfig.builder()
                                                          .overrides(Map.of(
                                                                  "org.foo:legacy-lib", OverrideConfig.license("Apache-2.0"),
                                                                  "org.bar:broken-lib", OverrideConfig.ignore()
                                                          ))
                                                          .build();

        assertThat(config.getOverrides()
                         .get("org.foo:legacy-lib")
                         .getLicense()).contains("Apache-2.0");
        assertThat(config.getOverrides()
                         .get("org.bar:broken-lib")
                         .isIgnore()).isTrue();
    }

    @Test
    void equalsAndHashCodeAreValueBased() {
        LicenseCheckerConfig a         = LicenseCheckerConfig.builder()
                                                             .projectLicense("MIT")
                                                             .build();
        LicenseCheckerConfig b         = LicenseCheckerConfig.builder()
                                                             .projectLicense("MIT")
                                                             .build();
        LicenseCheckerConfig different = LicenseCheckerConfig.builder()
                                                             .projectLicense("Apache-2.0")
                                                             .build();

        assertThat(a).isEqualTo(b)
                     .hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(different);
    }

    @Test
    void overrideConfigFactoriesProduceExpectedShapes() {
        OverrideConfig licenseOverride = OverrideConfig.license("Apache-2.0");
        OverrideConfig ignoreOverride  = OverrideConfig.ignore();

        assertThat(licenseOverride.getLicense()).contains("Apache-2.0");
        assertThat(licenseOverride.isIgnore()).isFalse();

        assertThat(ignoreOverride.getLicense()).isEmpty();
        assertThat(ignoreOverride.isIgnore()).isTrue();
    }
}
