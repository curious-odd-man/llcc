package com.github.curiousoddman.llcc.core.knowledgepack;

import java.util.Locale;

/**
 * A license's copyleft strength, as a factual classification (knowledge-packs.md
 * "Characteristics") — not a policy decision. Contrast with the {@code Decision}
 * enum Policy Packs will introduce in Phase 17, which says what to *do* about a
 * license; this enum only describes what the license *is*.
 */
public enum Copyleft {

    /**
     * No copyleft obligations (e.g. MIT, Apache-2.0, BSD).
     */
    NONE,

    /**
     * File-/library-scoped copyleft that doesn't extend to independently
     * distributed works (e.g. LGPL, MPL-2.0).
     */
    WEAK,

    /**
     * Copyleft that extends to the whole combined/derived work (e.g. GPL,
     * AGPL).
     */
    STRONG;

    /**
     * Parses the YAML scalar value of a license's {@code copyleft:} field.
     *
     * @throws IllegalArgumentException if {@code raw} doesn't match any
     *                                  known classification; the message
     *                                  lists the accepted values, for use
     *                                  directly in a validation error.
     */
    public static Copyleft fromYaml(String raw) {
        String normalized = raw == null ? "" : raw.trim()
                                                  .toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "none":
                return NONE;
            case "weak":
                return WEAK;
            case "strong":
                return STRONG;
            default:
                throw new IllegalArgumentException(
                        "must be one of: none, weak, strong (got '" + raw + "')");
        }
    }
}
