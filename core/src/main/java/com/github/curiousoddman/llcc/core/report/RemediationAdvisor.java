package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;

import java.util.List;

/**
 * Suggests remediation actions for one evaluated dependency (requirements.md Section 7
 * "Possible Actions", e.g. {@code "upgrade to 2.x"}, {@code "replace dependency"},
 * {@code "add approved override"}).
 *
 * <p>Kept as a small interface, separate from {@link ReportModelFactory}, so the suggestion
 * strategy can be swapped or extended later (e.g. once Knowledge Packs in a future version can
 * suggest an actual compatible upgrade version) without changing how the rest of the reporting
 * model is built.
 */
public interface RemediationAdvisor {

    /**
     * @param result a single dependency's policy evaluation outcome
     * @return human-readable suggestions, in priority order; empty if the entry needs no action
     */
    List<String> suggest(DependencyEvaluationResult result);
}
