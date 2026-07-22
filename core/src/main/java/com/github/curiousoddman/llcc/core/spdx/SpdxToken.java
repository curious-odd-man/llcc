package com.github.curiousoddman.llcc.core.spdx;

import java.util.Objects;

/**
 * A single lexical token produced by {@link SpdxTokenizer}, with its
 * position in the source expression for error reporting.
 */
public final class SpdxToken {

    private final SpdxTokenType type;
    private final String        text;
    private final int           position;

    public SpdxToken(SpdxTokenType type, String text, int position) {
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.text = Objects.requireNonNull(text, "text must not be null");
        this.position = position;
    }

    public SpdxTokenType getType() {
        return type;
    }

    /**
     * Raw source text for this token, e.g. {@code "Apache-2.0"} or
     * {@code "GPL-2.0+"}. Empty for {@link SpdxTokenType#EOF}.
     */
    public String getText() {
        return text;
    }

    /**
     * Zero-based offset into the source expression where this token starts.
     */
    public int getPosition() {
        return position;
    }

    @Override
    public String toString() {
        return type + "('" + text + "'@" + position + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SpdxToken)) {
            return false;
        }
        SpdxToken that = (SpdxToken) o;
        return position == that.position && type == that.type && text.equals(that.text);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, text, position);
    }
}
