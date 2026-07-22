package com.github.curiousoddman.llcc.core.engine;

import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.report.ReportModel;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The complete outcome of one {@link LicenseCheckEngine#run} — everything a plugin adapter needs
 * to write report files, print the console report, and decide whether to fail the build, without
 * having to re-derive any of it itself.
 */
public final class EngineResult {

    private final EvaluationResult          evaluationResult;
    private final ReportModel               reportModel;
    private final Map<ReportFormat, String> renderedReports;

    public EngineResult(EvaluationResult evaluationResult, ReportModel reportModel, Map<ReportFormat, String> renderedReports) {
        this.evaluationResult = Objects.requireNonNull(evaluationResult, "evaluationResult must not be null");
        this.reportModel = Objects.requireNonNull(reportModel, "reportModel must not be null");
        Objects.requireNonNull(renderedReports, "renderedReports must not be null");
        this.renderedReports = Collections.unmodifiableMap(new LinkedHashMap<>(renderedReports));
    }

    public EvaluationResult getEvaluationResult() {
        return evaluationResult;
    }

    public ReportModel getReportModel() {
        return reportModel;
    }

    /**
     * Every rendered report, keyed by format. Always contains {@link ReportFormat#CONSOLE};
     * additionally contains one entry per format requested via
     * {@code LicenseCheckerConfig#getReportFormats()} (requirements.md Section 6.7, Section 8).
     */
    public Map<ReportFormat, String> getRenderedReports() {
        return renderedReports;
    }

    public Optional<String> getRenderedReport(ReportFormat format) {
        Objects.requireNonNull(format, "format must not be null");
        return Optional.ofNullable(renderedReports.get(format));
    }

    /**
     * Convenience delegate for {@link EvaluationResult#hasFailures()} — whether the build should
     * be failed.
     */
    public boolean hasFailures() {
        return evaluationResult.hasFailures();
    }
}
