package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps {@code CheckLicensesMojo}'s {@code @Parameter} fields into
 * {@code core.config.LicenseCheckerConfig} (requirements.md Section 8; steps.md Phase 11), the
 * seam that makes Gradle and Maven behave identically by construction (prompt1.md Section 9) once
 * both hand their mapped config to the same {@code core.engine.LicenseCheckEngine}.
 *
 * <p>Kept as its own class, separate from {@code CheckLicensesMojo}, purely so it can be unit
 * tested with plain Java values without needing {@code maven-plugin-testing-harness}.
 */
public final class MavenConfigMapper {

    private MavenConfigMapper() {
    }

    public static LicenseCheckerConfig toConfig(
            String projectLicense,
            File policyFile,
            boolean failOnUnknown,
            List<String> includeScopes,
            List<String> excludeScopes,
            List<String> reportFormats
    ) {
        LicenseCheckerConfig.Builder builder = LicenseCheckerConfig.builder()
                .failOnUnknown(failOnUnknown)
                .includeScopes(toScopes("includeScopes", includeScopes))
                .excludeScopes(toScopes("excludeScopes", excludeScopes))
                .reportFormats(reportFormats == null ? List.of() : List.copyOf(reportFormats));

        if (projectLicense != null && !projectLicense.isBlank()) {
            builder.projectLicense(projectLicense);
        }
        if (policyFile != null) {
            builder.policyFile(policyFile.toPath());
        }

        return builder.build();
    }

    private static List<DependencyScope> toScopes(String propertyName, List<String> raw) {
        if (raw == null) {
            return List.of();
        }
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
