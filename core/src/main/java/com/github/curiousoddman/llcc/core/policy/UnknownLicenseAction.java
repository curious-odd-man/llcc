package com.github.curiousoddman.llcc.core.policy;

import java.util.Locale;

/**
 * What to do with a dependency whose resolved license doesn't match any of
 * the policy's {@code allow}, {@code deny}, or {@code warn} lists
 * (requirements.md §6.4 {@code unknown: fail}, prompt1.md §6 step 4).
 */
public enum UnknownLicenseAction {

    /**
     * Unmatched dependencies fail the build.
     */
    FAIL,

    /**
     * Unmatched dependencies are reported as {@code WARNING} but don't fail
     * the build.
     */
    WARN,

    /**
     * Unmatched dependencies are treated as {@code PASS}.
     */
    ALLOW,

    /**
     * Unmatched dependencies keep {@code EvaluationStatus.UNKNOWN}: shown in
     * reports, but don't fail the build on their own. This is the default
     * when a policy YAML omits the {@code unknown:} key — see
     * {@link Policy.Builder}.
     */
    UNKNOWN;

    /**
     * Parses the YAML scalar value of {@code unknown:}, e.g. {@code "fail"}.
     * Accepts {@code "pass"} as a synonym for {@code ALLOW} and
     * {@code "ignore"} as a synonym for {@code UNKNOWN}, matching the
     * vocabulary used elsewhere in the policy schema ({@code ignore: true}
     * on overrides).
     *
     * @throws IllegalArgumentException if {@code raw} doesn't match any
     *                                  known action; the message lists the
     *                                  accepted values, for use directly in
     *                                  a policy validation error.
     */
    public static UnknownLicenseAction fromYaml(String raw) {
        String normalized = raw == null ? "" : raw.trim()
                                                  .toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "fail":
                return FAIL;
            case "warn":
                return WARN;
            case "allow":
            case "pass":
                return ALLOW;
            case "unknown":
            case "ignore":
                return UNKNOWN;
            default:
                throw new IllegalArgumentException(
                        "must be one of: fail, warn, allow, unknown (got '" + raw + "')");
        }
    }
}
