package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.evaluation.DependencyEvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Default {@link RemediationAdvisor} (steps.md Phase 9): rule-of-thumb suggestions derived purely
 * from an entry's {@link EvaluationStatus} and matched rule — no network lookups, no knowledge of
 * actual available upgrade versions (that's out of scope for v1, see prompt1.md Section 12
 * "Dependency replacement recommendations").
 */
public final class DefaultRemediationAdvisor implements RemediationAdvisor {

    @Override
    public List<String> suggest(DependencyEvaluationResult result) {
        Objects.requireNonNull(result, "result must not be null");

        List<String> actions = new ArrayList<>();
        switch (result.getStatus()) {
            case FAIL:
                actions.add("upgrade to a version under a different license");
                actions.add("replace dependency");
                actions.add("add an approved override if this usage has been cleared");
                break;
            case WARNING:
                if (result.getMatchedRule()
                          .map(rule -> rule.startsWith("warn:"))
                          .orElse(false)) {
                    actions.add("review this license against your organization's policy");
                }
                actions.add("add an explicit allow/deny rule to the policy once reviewed");
                break;
            case UNKNOWN:
                actions.add("investigate the dependency's actual license");
                actions.add("add a manual override once the license is known");
                actions.add("add an explicit policy rule for this license");
                break;
            case PASS:
            default:
                break;
        }
        return Collections.unmodifiableList(actions);
    }
}
