package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GradleConfigMapperTest {

    private Project                 project;
    private LicenseCheckerExtension extension;

    @BeforeEach
    void setUp() {
        project = ProjectBuilder.builder()
                                .build();
        extension = project.getExtensions()
                           .create("licenseChecker", LicenseCheckerExtension.class);
    }

    @Test
    void mapsUnsetPropertiesToEmptyDefaults() {
        LicenseCheckerConfig config = GradleConfigMapper.toConfig(extension);

        assertThat(config.getProjectLicense()).isEmpty();
        assertThat(config.getPolicyFile()).isEmpty();
        assertThat(config.isFailOnUnknown()).isFalse();
        assertThat(config.getIncludeScopes()).isEmpty();
        assertThat(config.getExcludeScopes()).isEmpty();
        assertThat(config.getReportFormats()).isEmpty();
    }

    @Test
    void mapsEveryPropertyWhenSet() {
        extension.getProjectLicense()
                 .set("Apache-2.0");
        extension.getFailOnUnknown()
                 .set(true);
        extension.getIncludeScopes()
                 .set(List.of("compile", "runtime"));
        extension.getExcludeScopes()
                 .set(List.of("test"));
        extension.getReportFormats()
                 .set(List.of("json", "html"));
        extension.getPolicyFile()
                 .set(project.file("licenses.yml"));

        LicenseCheckerConfig config = GradleConfigMapper.toConfig(extension);

        assertThat(config.getProjectLicense()).contains("Apache-2.0");
        assertThat(config.isFailOnUnknown()).isTrue();
        assertThat(config.getIncludeScopes()).containsExactly(DependencyScope.COMPILE, DependencyScope.RUNTIME);
        assertThat(config.getExcludeScopes()).containsExactly(DependencyScope.TEST);
        assertThat(config.getReportFormats()).containsExactly("json", "html");
        assertThat(config.getPolicyFile()).contains(project.file("licenses.yml")
                                                           .toPath());
    }

    @Test
    void throwsConfigurationExceptionForInvalidScope() {
        extension.getIncludeScopes()
                 .set(List.of("system"));

        assertThatThrownBy(() -> GradleConfigMapper.toConfig(extension))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("includeScopes")
                .hasMessageContaining("system");
    }

    @Test
    void policyFileMapsToAbsolutePath() {
        Path expected = project.file("custom-policy.yml")
                               .toPath();
        extension.getPolicyFile()
                 .set(project.file("custom-policy.yml"));

        LicenseCheckerConfig config = GradleConfigMapper.toConfig(extension);

        assertThat(config.getPolicyFile()).contains(expected);
    }

    @Test
    void plainValuesOverloadMapsNullsToEmptyDefaults() {
        LicenseCheckerConfig config = GradleConfigMapper.toConfig(null, null, false, null, null, null);

        assertThat(config.getProjectLicense()).isEmpty();
        assertThat(config.getPolicyFile()).isEmpty();
        assertThat(config.isFailOnUnknown()).isFalse();
        assertThat(config.getIncludeScopes()).isEmpty();
        assertThat(config.getExcludeScopes()).isEmpty();
        assertThat(config.getReportFormats()).isEmpty();
    }

    @Test
    void plainValuesOverloadMapsEveryValueWhenProvided() {
        java.io.File policyFile = project.file("licenses.yml");

        LicenseCheckerConfig config = GradleConfigMapper.toConfig(
                "Apache-2.0", policyFile, true,
                List.of("compile", "runtime"), List.of("test"), List.of("json", "html"));

        assertThat(config.getProjectLicense()).contains("Apache-2.0");
        assertThat(config.getPolicyFile()).contains(policyFile.toPath());
        assertThat(config.isFailOnUnknown()).isTrue();
        assertThat(config.getIncludeScopes()).containsExactly(DependencyScope.COMPILE, DependencyScope.RUNTIME);
        assertThat(config.getExcludeScopes()).containsExactly(DependencyScope.TEST);
        assertThat(config.getReportFormats()).containsExactly("json", "html");
    }

    @Test
    void plainValuesOverloadTreatsBlankProjectLicenseAsUnset() {
        LicenseCheckerConfig config = GradleConfigMapper.toConfig("   ", null, false, null, null, null);

        assertThat(config.getProjectLicense()).isEmpty();
    }

    // --- policyPack / knowledgePacks (docs/implementation-plan-packs.md Phase 20) ---

    @Test
    void extensionMapsUnsetPolicyPackAndKnowledgePacksToEmpty() {
        LicenseCheckerConfig config = GradleConfigMapper.toConfig(extension);

        assertThat(config.getPolicyPack()).isEmpty();
        assertThat(config.getKnowledgePacks()).isEmpty();
    }

    @Test
    void extensionMapsPolicyPackAndKnowledgePacks() {
        extension.getPolicyPack()
                 .set("apache-2.0@1");
        extension.getKnowledgePacks()
                 .set(List.of("acme-corp", "other-org@2"));

        LicenseCheckerConfig config = GradleConfigMapper.toConfig(extension);

        assertThat(config.getPolicyPack()).contains(new com.github.curiousoddman.llc.core.config.PackReference("apache-2.0", "1"));
        assertThat(config.getKnowledgePacks()).containsExactly(
                new com.github.curiousoddman.llc.core.config.PackReference("acme-corp"),
                new com.github.curiousoddman.llc.core.config.PackReference("other-org", "2"));
    }

    @Test
    void oldSixArgOverloadStillWorksUnchanged() {
        LicenseCheckerConfig config = GradleConfigMapper.toConfig(
                "Apache-2.0", null, false, List.of(), List.of(), List.of());

        assertThat(config.getPolicyPack()).isEmpty();
        assertThat(config.getKnowledgePacks()).isEmpty();
    }

    @Test
    void plainValuesOverloadParsesPolicyPackWithPinnedVersion() {
        LicenseCheckerConfig config = GradleConfigMapper.toConfig(
                null, null, "apache-2.0@1", List.of(), false, null, null, null);

        assertThat(config.getPolicyPack()).contains(new com.github.curiousoddman.llc.core.config.PackReference("apache-2.0", "1"));
    }

    @Test
    void plainValuesOverloadRejectsMalformedPackReference() {
        assertThatThrownBy(() -> GradleConfigMapper.toConfig(
                null, null, "apache-2.0@", List.of(), false, null, null, null))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("policyPack");
    }
}
