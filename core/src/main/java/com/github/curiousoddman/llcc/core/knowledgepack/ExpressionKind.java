package com.github.curiousoddman.llcc.core.knowledgepack;

import java.util.Locale;

/**
 * Classifies a compound SPDX license expression documented in a Knowledge
 * Pack's {@code expressions:} map (knowledge-packs.md "SPDX Expressions"),
 * e.g. whether {@code "GPL-2.0 WITH Classpath-exception"} is an
 * {@link #EXCEPTION} or {@code "MIT OR Apache-2.0"} is an {@link #OR}.
 *
 * <p>This is purely descriptive metadata about the expression's shape, not
 * a re-implementation of {@code core.spdx.SpdxExpressionParser} — the
 * expression string itself is still validated for syntax via the existing
 * parser (see {@code YamlKnowledgePackLoader}).
 */
public enum ExpressionKind {

    AND,
    OR,
    EXCEPTION;

    /**
     * Parses the YAML scalar value of an expression entry's {@code kind:} field.
     *
     * @throws IllegalArgumentException if {@code raw} doesn't match any
     *                                  known kind; the message lists the
     *                                  accepted values, for use directly in
     *                                  a validation error.
     */
    public static ExpressionKind fromYaml(String raw) {
        String normalized = raw == null ? "" : raw.trim()
                                                  .toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "and":
                return AND;
            case "or":
                return OR;
            case "exception":
                return EXCEPTION;
            default:
                throw new IllegalArgumentException(
                        "must be one of: and, or, exception (got '" + raw + "')");
        }
    }
}
