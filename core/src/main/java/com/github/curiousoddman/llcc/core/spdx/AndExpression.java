package com.github.curiousoddman.llcc.core.spdx;

import java.util.Objects;

/**
 * {@code <left> AND <right>} — every operand's terms apply, e.g. a
 * dependency licensed under {@code LGPL-2.1-only AND MIT} is subject to
 * both licenses simultaneously.
 *
 * <p>{@code AND} binds tighter than {@link OrExpression} in the SPDX
 * expression grammar (i.e. {@code A OR B AND C} parses as
 * {@code A OR (B AND C)}), which is why {@link #toCanonicalString()} adds
 * parentheses around an {@link OrExpression} operand but never around a
 * nested {@code AND}.
 */
public final class AndExpression implements SpdxExpression {

    private final SpdxExpression left;
    private final SpdxExpression right;

    public AndExpression(SpdxExpression left, SpdxExpression right) {
        this.left = Objects.requireNonNull(left, "left must not be null");
        this.right = Objects.requireNonNull(right, "right must not be null");
    }

    public SpdxExpression getLeft() {
        return left;
    }

    public SpdxExpression getRight() {
        return right;
    }

    @Override
    public String toCanonicalString() {
        return wrapIfLowerPrecedence(left) + " AND " + wrapIfLowerPrecedence(right);
    }

    private static String wrapIfLowerPrecedence(SpdxExpression operand) {
        if (operand instanceof OrExpression) {
            return "(" + operand.toCanonicalString() + ")";
        }
        return operand.toCanonicalString();
    }

    @Override
    public String toString() {
        return toCanonicalString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AndExpression)) {
            return false;
        }
        AndExpression that = (AndExpression) o;
        return left.equals(that.left) && right.equals(that.right);
    }

    @Override
    public int hashCode() {
        return Objects.hash(left, right);
    }
}
