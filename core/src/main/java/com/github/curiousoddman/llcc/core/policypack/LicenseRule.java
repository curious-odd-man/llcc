package com.github.curiousoddman.llcc.core.policypack;

import java.util.Objects;

/**
 * A single per-license rule within a {@link PolicyPack}'s {@code licenses:}
 * map: what {@link Decision} applies, and — required, not optional — the
 * author-supplied explanation for why (requirements-policy-packs.md §7
 * "Decision Metadata": "Each rule should include explanation... The plugin
 * should display these explanations"). A rule with no {@code reason} is
 * rejected at load time by {@code YamlPolicyPackLoader}, since surfacing
 * that explanation in reports is the entire point of Policy Packs over a
 * flat {@code licenses.yml} allow/deny/warn list.
 */
public final class LicenseRule {

    private final Decision action;
    private final String   reason;

    private LicenseRule(Decision action, String reason) {
        this.action = Objects.requireNonNull(action, "action must not be null");
        this.reason = Objects.requireNonNull(reason, "reason must not be null");
        if (reason.trim()
                  .isEmpty()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
    }

    public static LicenseRule of(Decision action, String reason) {
        return new LicenseRule(action, reason);
    }

    public Decision getAction() {
        return action;
    }

    public String getReason() {
        return reason;
    }

    @Override
    public String toString() {
        return "LicenseRule{action=" + action + ", reason='" + reason + "'}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LicenseRule)) {
            return false;
        }
        LicenseRule that = (LicenseRule) o;
        return action == that.action && reason.equals(that.reason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(action, reason);
    }
}
