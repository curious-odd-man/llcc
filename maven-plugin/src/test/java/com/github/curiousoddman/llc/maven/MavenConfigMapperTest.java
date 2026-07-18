package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;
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
}
