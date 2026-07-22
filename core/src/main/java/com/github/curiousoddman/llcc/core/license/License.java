package com.github.curiousoddman.llcc.core.license;

import java.util.Objects;
import java.util.Optional;

/**
 * A license as detected for a dependency, before or after SPDX normalization
 * (requirements.md Section 6.2, Section 6.3).
 *
 * <p>{@link #getIdentifier()} may be a normalized SPDX identifier/expression
 * (e.g. {@code Apache-2.0}, {@code MIT OR Apache-2.0}), or a custom/free-text
 * license name when the discovery source couldn't resolve one (requirements.md
 * Section 6.3 "custom license names"). Whether a given identifier parses as a
 * valid SPDX expression is determined later by {@code core.spdx}, not here.
 *
 * <p>Populated by the Phase 8 license discovery chain; consumed by the Phase 4
 * policy evaluation engine and the Phase 10 report generators.
 */
public final class License {

    private final String        identifier;
    private final LicenseSource source;
    private final String        rawText;

    public License(String identifier, LicenseSource source) {
        this(identifier, source, null);
    }

    public License(String identifier, LicenseSource source, String rawText) {
        this.identifier = Objects.requireNonNull(identifier, "identifier must not be null");
        this.source = Objects.requireNonNull(source, "source must not be null");
        this.rawText = rawText;
    }

    /**
     * Normalized SPDX identifier/expression, or a custom license name if the
     * source text didn't resolve to one.
     */
    public String getIdentifier() {
        return identifier;
    }

    /**
     * Which discovery step (requirements.md Section 6.2) produced this
     * license, used both for report attribution (Section 7) and for
     * conflict-priority ordering (Section 6.2 "if multiple sources disagree").
     */
    public LicenseSource getSource() {
        return source;
    }

    /**
     * The original, unnormalized text this license was detected from, where
     * available (e.g. the raw POM {@code <name>} or manifest header value).
     */
    public Optional<String> getRawText() {
        return Optional.ofNullable(rawText);
    }

    @Override
    public String toString() {
        return identifier + " (" + source + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof License)) {
            return false;
        }
        License license = (License) o;
        return identifier.equals(license.identifier)
                && source == license.source
                && Objects.equals(rawText, license.rawText);
    }

    @Override
    public int hashCode() {
        return Objects.hash(identifier, source, rawText);
    }
}
