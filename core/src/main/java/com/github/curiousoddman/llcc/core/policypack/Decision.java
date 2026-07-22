package com.github.curiousoddman.llcc.core.policypack;

import java.util.Locale;

/**
 * The build outcome a {@link LicenseRule} assigns to a specific license
 * (requirements-policy-packs.md §6 "Decision Types"):
 *
 * <pre>
 * Decision | Build
 * ---------|-----------------------
 * allow    | Continue
 * warn     | Continue with warning
 * deny     | Fail
 * unknown  | Configurable
 * </pre>
 *
 * <p>Deliberately separate from {@code core.policy.UnknownLicenseAction},
 * even though the two vocabularies overlap: this enum is assigned <em>per
 * license</em> by a {@link LicenseRule} (a Policy Pack author can explicitly
 * mark one specific license {@code unknown} to defer its handling), whereas
 * {@code UnknownLicenseAction} only ever describes the single fallback for
 * licenses matching <em>no</em> rule at all.
 */
public enum Decision {

    ALLOW,
    WARN,
    DENY,
    UNKNOWN;

    /**
     * Parses the YAML scalar value of a rule's {@code action:} field.
     *
     * @throws IllegalArgumentException if {@code raw} doesn't match any
     *                                  known decision; the message lists
     *                                  the accepted values, for use
     *                                  directly in a validation error.
     */
    public static Decision fromYaml(String raw) {
        String normalized = raw == null ? "" : raw.trim()
                                                  .toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "allow":
                return ALLOW;
            case "warn":
                return WARN;
            case "deny":
                return DENY;
            case "unknown":
                return UNKNOWN;
            default:
                throw new IllegalArgumentException(
                        "must be one of: allow, warn, deny, unknown (got '" + raw + "')");
        }
    }
}
