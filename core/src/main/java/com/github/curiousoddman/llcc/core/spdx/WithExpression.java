package com.github.curiousoddman.llcc.core.spdx;

import java.util.Objects;

/**
 * {@code <license-id> WITH <exception-id>}, e.g.
 * {@code GPL-2.0-only WITH Classpath-exception-2.0}.
 *
 * <p>Per the SPDX expression grammar, {@code WITH} only ever attaches to a
 * single {@code simple-expression}, never to a compound {@code AND}/{@code OR}
 * expression — {@code (MIT OR Apache-2.0) WITH Foo} is not valid SPDX and
 * {@link DefaultSpdxExpressionParser} rejects it. That's why
 * {@link #getLicense()} is typed as {@link LicenseIdExpression} rather than
 * the general {@link SpdxExpression}.
 */
public final class WithExpression implements SpdxExpression {

    private final LicenseIdExpression license;
    private final String              exceptionIdentifier;

    public WithExpression(LicenseIdExpression license, String exceptionIdentifier) {
        this.license = Objects.requireNonNull(license, "license must not be null");
        this.exceptionIdentifier = Objects.requireNonNull(exceptionIdentifier, "exceptionIdentifier must not be null");
        if (exceptionIdentifier.isEmpty()) {
            throw new IllegalArgumentException("exceptionIdentifier must not be empty");
        }
    }

    public LicenseIdExpression getLicense() {
        return license;
    }

    /**
     * The SPDX exception id, e.g. {@code Classpath-exception-2.0}. Not
     * validated against the official SPDX exception list — see
     * {@link LicenseIdExpression} javadoc for why that's out of scope here.
     */
    public String getExceptionIdentifier() {
        return exceptionIdentifier;
    }

    @Override
    public String toCanonicalString() {
        return license.toCanonicalString() + " WITH " + exceptionIdentifier;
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
        if (!(o instanceof WithExpression)) {
            return false;
        }
        WithExpression that = (WithExpression) o;
        return license.equals(that.license) && exceptionIdentifier.equals(that.exceptionIdentifier);
    }

    @Override
    public int hashCode() {
        return Objects.hash(license, exceptionIdentifier);
    }
}
