package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Maps Gradle-side configuration into {@code core.config.LicenseCheckerConfig} (requirements.md
 * Section 8; steps.md Phase 11), the seam that makes Gradle and Maven behave identically by
 * construction (prompt1.md Section 9) once both hand their mapped config to the same
 * {@code core.engine.LicenseCheckEngine}.
 *
 * <p>{@link #toConfig(String, File, boolean, List, List, List)} takes plain values rather than a
 * {@link LicenseCheckerExtension} directly so both it and {@link CheckLicensesTask} (which reads
 * its own {@code @Input} properties, not the extension, once Gradle-managed for incremental build
 * support — see that class's javadoc) can share one mapping implementation. The
 * {@link #toConfig(LicenseCheckerExtension)} overload remains for callers (and tests) that only
 * have the extension itself.
 */
public final class GradleConfigMapper {

    private GradleConfigMapper() {
    }

    public static LicenseCheckerConfig toConfig(LicenseCheckerExtension extension) {
        Objects.requireNonNull(extension, "extension must not be null");
        return toConfig(
                extension.getProjectLicense().getOrNull(),
                extension.getPolicyFile().isPresent() ? extension.getPolicyFile().get().getAsFile() : null,
                extension.getFailOnUnknown().getOrElse(false),
                extension.getIncludeScopes().getOrElse(List.of()),
                extension.getExcludeScopes().getOrElse(List.of()),
                extension.getReportFormats().getOrElse(List.of()));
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
