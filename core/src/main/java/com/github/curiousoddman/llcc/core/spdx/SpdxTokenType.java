package com.github.curiousoddman.llcc.core.spdx;

/**
 * Kinds of token produced by {@link SpdxTokenizer}.
 *
 * <p>{@code AND}, {@code OR}, and {@code WITH} are only recognized as
 * keywords when they appear in upper case, per the SPDX license expression
 * grammar; any other casing (e.g. {@code and}) lexes as {@link #IDENTIFIER}.
 */
public enum SpdxTokenType {

    IDENTIFIER,
    AND,
    OR,
    WITH,
    LPAREN,
    RPAREN,
    EOF
}
