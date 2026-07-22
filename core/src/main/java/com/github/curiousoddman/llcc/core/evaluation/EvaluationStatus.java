package com.github.curiousoddman.llcc.core.evaluation;

/**
 * Outcome of evaluating a single dependency against policy (requirements.md
 * Section 6.4), and also the aggregate outcome of a whole build
 * (requirements.md Section 9 console/JSON output).
 *
 * <p>Declared in ascending severity — see {@link #severity()}, used by the
 * Phase 4 evaluation engine when aggregating per-dependency results into an
 * overall {@code EvaluationResult} status (the most severe status present
 * wins). The exact mapping of {@code unknown: <action>} onto one of these
 * values is decided by the Phase 4 policy evaluator, not by this enum.
 */
public enum EvaluationStatus {

    PASS,
    UNKNOWN,
    WARNING,
    FAIL;

    /**
     * Higher value = more severe. Used by the Phase 4 evaluation engine to
     * derive an overall status from a list of per-dependency results
     * (the overall status is the most severe status present).
     */
    public int severity() {
        return ordinal();
    }
}
