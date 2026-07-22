package com.github.curiousoddman.llcc.core.spdx;

import java.util.Objects;

/**
 * A single license identifier, e.g. {@code Apache-2.0}, {@code GPL-2.0-only},
 * or a custom {@code LicenseRef-my-license}, optionally suffixed with
 * {@code +} to mean "this version or any later version" (SPDX license
 * expression grammar, {@code simple-expression}).
 *
 * <p>Whether {@link #getIdentifier()} is a real, registered SPDX license id
 * is not checked here — this class only represents parsed syntax. Validating
 * against the SPDX license list is a discovery/reporting concern (Phase 8),
 * not a parsing one; unrecognized ids and {@code LicenseRef-} custom ids are
 * both represented identically by this class.
 */
public final class LicenseIdExpression implements SpdxExpression {

    private final String  identifier;
    private final boolean orLater;

    public LicenseIdExpression(String identifier, boolean orLater) {
        this.identifier = Objects.requireNonNull(identifier, "identifier must not be null");
        if (identifier.isEmpty()) {
            throw new IllegalArgumentException("identifier must not be empty");
        }
        this.orLater = orLater;
    }

    /**
     * The license id text itself, without the trailing {@code +} if present.
     */
    public String getIdentifier() {
        return identifier;
    }

    /**
     * {@code true} if this id carried the "or later" {@code +} suffix, e.g.
     * {@code GPL-2.0+}.
     */
    public boolean isOrLater() {
        return orLater;
    }

    /**
     * {@code true} if this is a project-specific custom license id rather
     * than one from the official SPDX license list (SPDX expression
     * grammar, {@code license-ref}).
     */
    public boolean isLicenseRef() {
        return identifier.startsWith("LicenseRef-");
    }

    @Override
    public String toCanonicalString() {
        return orLater ? identifier + "+" : identifier;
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
        if (!(o instanceof LicenseIdExpression)) {
            return false;
        }
        LicenseIdExpression that = (LicenseIdExpression) o;
        return orLater == that.orLater && identifier.equals(that.identifier);
    }

    @Override
    public int hashCode() {
        return Objects.hash(identifier, orLater);
    }
}
