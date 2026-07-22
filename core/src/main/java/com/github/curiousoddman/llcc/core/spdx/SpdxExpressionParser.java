package com.github.curiousoddman.llcc.core.spdx;

/**
 * Parses SPDX license expressions (identifiers, AND, OR, WITH &lt;exception&gt;,
 * parenthesized grouping) into an {@link SpdxExpression} tree.
 *
 * <p>v1 ships {@link DefaultSpdxExpressionParser}, a minimal custom
 * implementation (see prompt1.md Section 5, Option B) rather than
 * {@code org.spdx:spdx-tools}, to keep the dependency footprint small and
 * the build offline-safe. This interface exists so the implementation can
 * be swapped later without touching callers.
 */
public interface SpdxExpressionParser {

    /**
     * @throws SpdxExpressionSyntaxException if {@code expression} is blank
     *                                       or is not syntactically valid
     */
    SpdxExpression parse(String expression);
}
