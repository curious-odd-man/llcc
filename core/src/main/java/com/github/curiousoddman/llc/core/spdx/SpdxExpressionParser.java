package com.github.curiousoddman.llc.core.spdx;

/**
 * Parses SPDX license expressions (identifiers, AND, OR, WITH &lt;exception&gt;,
 * parenthesized grouping) into an {@link SpdxExpression} tree.
 *
 * <p>v1 ships a minimal custom implementation (see prompt1.md Section 5,
 * Option B) rather than {@code org.spdx:spdx-tools}, to keep the dependency
 * footprint small and the build offline-safe. This interface exists so the
 * implementation can be swapped later without touching callers.
 *
 * <p>Implemented in Phase 2 of steps.md. This is a placeholder from Phase 0.
 */
public interface SpdxExpressionParser {

    SpdxExpression parse(String expression);
}
