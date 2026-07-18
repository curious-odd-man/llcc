package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Maps the {@code licenseChecker { ... }} DSL extension into
 * {@code core.config.LicenseCheckerConfig} (requirements.md Section 8; steps.md Phase 11),
 * the seam that makes Gradle and Maven behave identically by construction (prompt1.md Section 9)
 * once both hand their mapped config to the same {@code core.engine.LicenseCheckEngine}.
 *
 * <p>Kept as its own class, separate from {@link CheckLicensesTask}, purely so it can be unit
 * tested against a {@link LicenseCheckerExtension} built via
 * {@code org.gradle.testfixtures.ProjectBuilder} without needing a full Gradle TestKit build.
 */
public final class GradleConfigMapper {

    private GradleConfigMapper() {
    }

    public static LicenseCheckerConfig toConfig(LicenseCheckerExtension extension) {
        Objects.requireNonNull(extension, "extension must not be null");

        LicenseCheckerConfig.Builder builder = LicenseCheckerConfig.builder()
                .failOnUnknown(extension.getFailOnUnknown().getOrElse(false))
                .includeScopes(toScopes("includeScopes", extension.getIncludeScopes().getOrElse(List.of())))
                .excludeScopes(toScopes("excludeScopes", extension.getExcludeScopes().getOrElse(List.of())))
                .reportFormats(extension.getReportFormats().getOrElse(List.of()));

        if (extension.getProjectLicense().isPresent()) {
            builder.projectLicense(extension.getProjectLicense().get());
        }
        if (extension.getPolicyFile().isPresent()) {
            builder.policyFile(extension.getPolicyFile().get().getAsFile().toPath());
        }

        return builder.build();
    }

    private static List<DependencyScope> toScopes(String propertyName, List<String> raw) {
        List<DependencyScope> scopes = new ArrayList<>(raw.size());
        for (String value : raw) {
            try {
                scopes.add(DependencyScope.fromConfigValue(value));
            } catch (IllegalArgumentException e) {
                throw new LicenseCheckerConfigurationException(
                        "Invalid entry in " + propertyName + ": " + e.getMessage(), e);
            }
        }
        return scopes;
    }
}
