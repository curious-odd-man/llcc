package com.github.curiousoddman.llcc.core.report;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The report formats supported in v1 (requirements.md Section 6.7 / prompt1.md Section 8
 * {@code reportFormats}).
 *
 * <p>{@link #getConfigValue()} is the lowercase token used in Gradle/Maven configuration (e.g.
 * {@code reportFormats.set(listOf("json", "html"))}). {@link #getFileExtension()} is empty for
 * {@link #CONSOLE}, which is always printed rather than written to a file (prompt1.md Section 8:
 * "Console ... is the default and always runs ... since it drives the build failure / CI log
 * output").
 */
public enum ReportFormat {

    CONSOLE("console", null),
    JSON("json", "json"),
    XML("xml", "xml"),
    MARKDOWN("markdown", "md"),
    HTML("html", "html");

    private final String configValue;
    private final String fileExtension;

    ReportFormat(String configValue, String fileExtension) {
        this.configValue = configValue;
        this.fileExtension = fileExtension;
    }

    public String getConfigValue() {
        return configValue;
    }

    /**
     * The extension (without leading dot) a file written in this format should use, e.g.
     * {@code "json"}. Empty for {@link #CONSOLE}, which is never written to a file.
     */
    public Optional<String> getFileExtension() {
        return Optional.ofNullable(fileExtension);
    }

    public boolean isFileBased() {
        return fileExtension != null;
    }

    /**
     * Parses a config value such as the strings a Gradle/Maven user writes in
     * {@code reportFormats}. Case-insensitive; also accepts {@code "md"} as a shorthand alias for
     * {@link #MARKDOWN}.
     *
     * @throws IllegalArgumentException if {@code raw} doesn't match any known format; the message
     *                                  lists the accepted values, for use directly in
     *                                  configuration validation errors.
     */
    public static ReportFormat fromConfigValue(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String normalized = raw.trim()
                               .toLowerCase(Locale.ROOT);
        if ("md".equals(normalized)) {
            return MARKDOWN;
        }
        for (ReportFormat format : values()) {
            if (format.configValue.equals(normalized)) {
                return format;
            }
        }
        throw new IllegalArgumentException(
                "Unknown report format '" + raw + "'; expected one of: console, json, xml, markdown, html");
    }
}
