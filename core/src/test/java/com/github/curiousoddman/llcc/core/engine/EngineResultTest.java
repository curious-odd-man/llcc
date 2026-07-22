package com.github.curiousoddman.llcc.core.engine;

import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.report.ReportModel;
import com.github.curiousoddman.llcc.core.report.ReportModelFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EngineResultTest {

    @Test
    void exposesRenderedReportsByFormat() {
        EvaluationResult evaluationResult = new EvaluationResult(List.of());
        ReportModel      reportModel      = ReportModelFactory.createDefault(evaluationResult);
        EngineResult     result           = new EngineResult(evaluationResult, reportModel, Map.of(ReportFormat.CONSOLE, "hello"));

        assertThat(result.getRenderedReport(ReportFormat.CONSOLE)).contains("hello");
        assertThat(result.getRenderedReport(ReportFormat.JSON)).isEmpty();
    }

    @Test
    void hasFailuresDelegatesToEvaluationResult() {
        EvaluationResult evaluationResult = new EvaluationResult(List.of());
        ReportModel      reportModel      = ReportModelFactory.createDefault(evaluationResult);
        EngineResult     result           = new EngineResult(evaluationResult, reportModel, Map.of());

        assertThat(result.hasFailures()).isFalse();
    }

    @Test
    void renderedReportsMapIsUnmodifiable() {
        EvaluationResult evaluationResult = new EvaluationResult(List.of());
        ReportModel      reportModel      = ReportModelFactory.createDefault(evaluationResult);
        EngineResult     result           = new EngineResult(evaluationResult, reportModel, Map.of(ReportFormat.CONSOLE, "hello"));

        assertThatThrownBy(() -> result.getRenderedReports()
                                       .put(ReportFormat.JSON, "oops"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void constructorRejectsNulls() {
        EvaluationResult evaluationResult = new EvaluationResult(List.of());
        ReportModel      reportModel      = ReportModelFactory.createDefault(evaluationResult);

        assertThatThrownBy(() -> new EngineResult(null, reportModel, Map.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EngineResult(evaluationResult, null, Map.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new EngineResult(evaluationResult, reportModel, null))
                .isInstanceOf(NullPointerException.class);
    }
}
