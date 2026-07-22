package com.github.curiousoddman.llcc.gradle;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.config.PackReference;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.engine.LicenseCheckerConfigurationException;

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
 * <p>{@link #toConfig(String, File, String, List, boolean, List, List, List)} takes plain values
 * rather than a {@link LicenseCheckerExtension} directly so both it and {@link CheckLicensesTask}
 * (which reads its own {@code @Input} properties, not the extension, once Gradle-managed for
 * incremental build support — see that class's javadoc) can share one mapping implementation. The
 * {@link #toConfig(LicenseCheckerExtension)} overload remains for callers (and tests) that only
 * have the extension itself. The original 6-arg {@link #toConfig(String, File, boolean, List, List, List)}
 * (predating {@code policyPack}/{@code knowledgePacks}, docs/implementation-plan-packs.md Phase 20)
 * is kept as a thin wrapper so existing callers don't break.
 */
public final class GradleConfigMapper {

    private GradleConfigMapper() {
    }

    public static LicenseCheckerConfig toConfig(LicenseCheckerExtension extension) {
        Objects.requireNonNull(extension, "extension must not be null");
        return toConfig(
                extension.getProjectLicense()
                         .getOrNull(),
                extension.getPolicyFile()
                         .isPresent() ? extension.getPolicyFile()
                                                 .get()
                                                 .getAsFile() : null,
                extension.getPolicyPack()
                         .getOrNull(),
                extension.getKnowledgePacks()
                         .getOrElse(List.of()),
                extension.getFailOnUnknown()
                         .getOrElse(false),
                extension.getIncludeScopes()
                         .getOrElse(List.of()),
                extension.getExcludeScopes()
                         .getOrElse(List.of()),
                extension.getReportFormats()
                         .getOrElse(List.of()));
    }

    /**
     * Predates {@code policyPack}/{@code knowledgePacks} (docs/implementation-plan-packs.md
     * Phase 20); kept, unchanged, as a thin wrapper over the full overload below so existing
     * callers of this exact signature don't break.
     */
    public static LicenseCheckerConfig toConfig(
            String projectLicense,
            File policyFile,
            boolean failOnUnknown,
            List<String> includeScopes,
            List<String> excludeScopes,
            List<String> reportFormats
    ) {
        return toConfig(projectLicense, policyFile, null, List.of(),
                failOnUnknown, includeScopes, excludeScopes, reportFormats);
    }

    public static LicenseCheckerConfig toConfig(
            String projectLicense,
            File policyFile,
            String policyPack,
            List<String> knowledgePacks,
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
        if (policyPack != null && !policyPack.isBlank()) {
            builder.policyPack(parsePackReference("policyPack", policyPack));
        }
        builder.knowledgePacks(toPackReferences("knowledgePacks", knowledgePacks));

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

    private static List<PackReference> toPackReferences(String propertyName, List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<PackReference> references = new ArrayList<>(raw.size());
        for (String value : raw) {
            references.add(parsePackReference(propertyName, value));
        }
        return references;
    }

    /**
     * Parses a pack reference in {@code "id"} (latest version) or {@code "id@version"} (pinned)
     * form, e.g. {@code "apache-2.0"} or {@code "apache-2.0@1"}.
     */
    private static PackReference parsePackReference(String propertyName, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new LicenseCheckerConfigurationException(
                    "Invalid entry in " + propertyName + ": must not be blank");
        }
        int at = raw.indexOf('@');
        if (at < 0) {
            return new PackReference(raw.trim());
        }
        String id      = raw.substring(0, at)
                            .trim();
        String version = raw.substring(at + 1)
                            .trim();
        if (id.isEmpty() || version.isEmpty()) {
            throw new LicenseCheckerConfigurationException(
                    "Invalid entry in " + propertyName + ": '" + raw + "' must be in \"id\" or \"id@version\" form");
        }
        return new PackReference(id, version);
    }
}
