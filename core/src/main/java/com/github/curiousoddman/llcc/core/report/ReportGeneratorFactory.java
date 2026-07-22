package com.github.curiousoddman.llcc.core.report;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Looks up the {@link ReportGenerator} implementation for a given {@link ReportFormat}
 * (prompt1.md Section 9 {@code reportFormats}).
 *
 * <p>The Phase 11 Gradle/Maven adapters use this to turn a user's configured list of format
 * strings into generator instances, without needing to know about every {@code XxxReportGenerator}
 * class individually.
 */
public final class ReportGeneratorFactory {

    private static final Map<ReportFormat, Supplier<ReportGenerator>> GENERATORS = defaults();

    private ReportGeneratorFactory() {
    }

    public static ReportGenerator forFormat(ReportFormat format) {
        Objects.requireNonNull(format, "format must not be null");
        Supplier<ReportGenerator> supplier = GENERATORS.get(format);
        if (supplier == null) {
            throw new IllegalArgumentException("No report generator registered for format: " + format);
        }
        return supplier.get();
    }

    private static Map<ReportFormat, Supplier<ReportGenerator>> defaults() {
        Map<ReportFormat, Supplier<ReportGenerator>> generators = new EnumMap<>(ReportFormat.class);
        generators.put(ReportFormat.CONSOLE, ConsoleReportGenerator::new);
        generators.put(ReportFormat.JSON, JsonReportGenerator::new);
        generators.put(ReportFormat.XML, XmlReportGenerator::new);
        generators.put(ReportFormat.MARKDOWN, MarkdownReportGenerator::new);
        generators.put(ReportFormat.HTML, HtmlReportGenerator::new);
        return Collections.unmodifiableMap(generators);
    }
}
