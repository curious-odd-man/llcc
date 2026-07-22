package com.github.curiousoddman.llcc.core.spdx;

/**
 * Parsed representation of an SPDX license expression, e.g.
 * {@code MIT OR Apache-2.0} or {@code GPL-2.0-only WITH Classpath-exception-2.0}.
 *
 * <p>Produced by {@link SpdxExpressionParser}. The concrete node types are:
 * <ul>
 *     <li>{@link LicenseIdExpression} — a single license or {@code LicenseRef-}
 *     identifier, optionally with the "or later" {@code +} suffix</li>
 *     <li>{@link WithExpression} — {@code <license-id> WITH <exception-id>}</li>
 *     <li>{@link AndExpression} — conjunction, requires every operand</li>
 *     <li>{@link OrExpression} — disjunction, requires at least one operand</li>
 * </ul>
 *
 * <p>Consumers that need to walk the tree (e.g. the Phase 4 policy evaluator)
 * can do so with {@code instanceof} on those four types, since v1 keeps this
 * as a small closed set rather than introducing a visitor abstraction ahead
 * of a second consumer that would justify it.
 */
public interface SpdxExpression {

    /**
     * Re-renders this expression as SPDX license expression syntax. Not
     * guaranteed to be byte-identical to whatever was originally parsed
     * (e.g. redundant parentheses are dropped), but always round-trips:
     * parsing the result again produces an equivalent tree.
     */
    String toCanonicalString();
}
