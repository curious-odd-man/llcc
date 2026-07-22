package com.github.curiousoddman.llcc.core.spdx;

import java.util.Objects;

/**
 * {@code <left> OR <right>} — a choice between operands, e.g. a dependency
 * dual-licensed as {@code MIT OR Apache-2.0} may be consumed under either.
 *
 * <p>{@code OR} is the lowest-precedence operator in the SPDX expression
 * grammar, so unlike {@link AndExpression}, {@link #toCanonicalString()}
 * never needs to parenthesize its operands: a nested {@code AND} binds
 * tighter already, and a nested {@code OR} is the same operator (left
 * associative), so re-parsing without parens still yields an equivalent
 * tree either way.
 */
public final class OrExpression implements SpdxExpression {

    private final SpdxExpression left;
    private final SpdxExpression right;

    public OrExpression(SpdxExpression left, SpdxExpression right) {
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
        return left.toCanonicalString() + " OR " + right.toCanonicalString();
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
        if (!(o instanceof OrExpression)) {
            return false;
        }
        OrExpression that = (OrExpression) o;
        return left.equals(that.left) && right.equals(that.right);
    }

    @Override
    public int hashCode() {
        return Objects.hash(left, right);
    }
}
