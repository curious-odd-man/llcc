package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.config.PackReference;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.engine.LicenseCheckerConfigurationException;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MavenConfigMapperTest {

    @Test
    void mapsNullOrEmptyInputsToEmptyDefaults() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(null, null, false, null, null, null);

        assertThat(config.getProjectLicense()).isEmpty();
        assertThat(config.getPolicyFile()).isEmpty();
        assertThat(config.isFailOnUnknown()).isFalse();
        assertThat(config.getIncludeScopes()).isEmpty();
        assertThat(config.getExcludeScopes()).isEmpty();
        assertThat(config.getReportFormats()).isEmpty();
    }

    @Test
    void mapsEveryParameterWhenProvided() {
        File policyFile = new File("licenses.yml");

        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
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
    void blankProjectLicenseIsTreatedAsUnset() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig("   ", null, false, null, null, null);

        assertThat(config.getProjectLicense()).isEmpty();
    }

    @Test
    void throwsConfigurationExceptionForInvalidScope() {
        assertThatThrownBy(() -> MavenConfigMapper.toConfig(
                null, null, false, List.of("system"), null, null))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("includeScopes")
                .hasMessageContaining("system");
    }

    @Test
    void throwsConfigurationExceptionForInvalidExcludeScope() {
        assertThatThrownBy(() -> MavenConfigMapper.toConfig(
                null, null, false, null, List.of("bogus"), null))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("excludeScopes");
    }

    // --- policyPack / knowledgePacks (docs/implementation-plan-packs.md Phase 20) ---

    @Test
    void oldSixArgOverloadStillWorksUnchanged() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
                "Apache-2.0", new File("licenses.yml"), false, List.of("compile"), List.of(), List.of("json"));

        assertThat(config.getPolicyPack()).isEmpty();
        assertThat(config.getKnowledgePacks()).isEmpty();
    }

    @Test
    void parsesPolicyPackWithoutVersion() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
                null, null, "apache-2.0", List.of(), false, null, null, null);

        assertThat(config.getPolicyPack()).contains(new PackReference("apache-2.0"));
    }

    @Test
    void parsesPolicyPackWithPinnedVersion() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
                null, null, "apache-2.0@1", List.of(), false, null, null, null);

        assertThat(config.getPolicyPack()).contains(new PackReference("apache-2.0", "1"));
    }

    @Test
    void blankPolicyPackIsTreatedAsUnset() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
                null, null, "   ", List.of(), false, null, null, null);

        assertThat(config.getPolicyPack()).isEmpty();
    }

    @Test
    void parsesMultipleKnowledgePacksWithAndWithoutVersions() {
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
                null, null, null, List.of("acme-corp", "other-org@2"), false, null, null, null);

        assertThat(config.getKnowledgePacks()).containsExactly(
                new PackReference("acme-corp"), new PackReference("other-org", "2"));
    }

    @Test
    void rejectsMalformedPackReference() {
        assertThatThrownBy(() -> MavenConfigMapper.toConfig(
                null, null, "apache-2.0@", List.of(), false, null, null, null))
                .isInstanceOf(LicenseCheckerConfigurationException.class)
                .hasMessageContaining("policyPack");
    }

    @Test
    void bothPolicyFileAndPolicyPackCanBeMappedIndependently() {
        // MavenConfigMapper itself doesn't enforce mutual exclusivity - that's
        // core.engine.LicenseCheckEngine's job - so both simply map through here.
        LicenseCheckerConfig config = MavenConfigMapper.toConfig(
                null, new File("licenses.yml"), "apache-2.0", List.of(), false, null, null, null);

        assertThat(config.getPolicyFile()).isPresent();
        assertThat(config.getPolicyPack()).isPresent();
    }
}
