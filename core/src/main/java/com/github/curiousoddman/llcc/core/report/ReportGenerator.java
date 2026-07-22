package com.github.curiousoddman.llcc.core.report;

/**
 * Renders a {@link ReportModel} into one output format (requirements.md Section 6.7;
 * prompt1.md Section 8: "All five formats ... are implemented behind a common
 * {@code ReportGenerator} interface, one implementation per format, all consuming the same
 * ... model").
 *
 * <p>Implementations are pure functions of {@link ReportModel}: no I/O, no filesystem access, no
 * wall-clock reads. Writing the returned string to a file (or the build log, for
 * {@link ConsoleReportGenerator}) is the Phase 11 plugin adapters' job, not this interface's.
 * Since {@link ReportModel} is already sorted deterministically, every implementation's output is
 * byte-identical for identical input (requirements.md Section 14 / Section 16).
 */
public interface ReportGenerator {

    /**
     * Which {@link ReportFormat} this generator produces.
     */
    ReportFormat getFormat();

    /**
     * Renders the full report as a single string.
     *
     * @throws ReportGenerationException if the underlying rendering library fails unexpectedly
     */
    String generate(ReportModel model);
}
