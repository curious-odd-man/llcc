package com.github.curiousoddman.llcc.core.spdx;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Splits a raw SPDX license expression string into a flat list of
 * {@link SpdxToken}s (steps.md Phase 2 "Implement tokenizer").
 *
 * <p>Recognizes: {@code (}, {@code )}, the keywords {@code AND}/{@code OR}/
 * {@code WITH} (upper case only — see {@link SpdxTokenType}), and
 * identifiers made of letters, digits, {@code .}, and {@code -} (which
 * covers both plain SPDX license/exception ids like {@code Apache-2.0} and
 * {@code LicenseRef-} custom ids), optionally followed immediately by a
 * single trailing {@code +} ("or later" marker, e.g. {@code GPL-2.0+}).
 * Whitespace between tokens is required and is otherwise ignored.
 *
 * <p>Whether a trailing {@code +} or a {@code LicenseRef-} prefix is
 * actually legal in a given position (e.g. {@code +} on an exception id is
 * not) is a grammar concern, not a lexical one, so it's left to
 * {@link DefaultSpdxExpressionParser} to reject.
 */
public final class SpdxTokenizer {

    private static final String AND_KEYWORD  = "AND";
    private static final String OR_KEYWORD   = "OR";
    private static final String WITH_KEYWORD = "WITH";

    private SpdxTokenizer() {
    }

    public static List<SpdxToken> tokenize(String expression) {
        Objects.requireNonNull(expression, "expression must not be null");
        List<SpdxToken> tokens = new ArrayList<>();
        int             pos    = 0;
        int             length = expression.length();

        while (pos < length) {
            char c = expression.charAt(pos);

            if (Character.isWhitespace(c)) {
                pos++;
                continue;
            }

            if (c == '(') {
                tokens.add(new SpdxToken(SpdxTokenType.LPAREN, "(", pos));
                pos++;
                continue;
            }

            if (c == ')') {
                tokens.add(new SpdxToken(SpdxTokenType.RPAREN, ")", pos));
                pos++;
                continue;
            }

            if (isIdentifierChar(c)) {
                int start = pos;
                while (pos < length && isIdentifierChar(expression.charAt(pos))) {
                    pos++;
                }
                if (pos < length && expression.charAt(pos) == '+') {
                    pos++;
                }
                String text = expression.substring(start, pos);
                tokens.add(new SpdxToken(keywordOrIdentifier(text), text, start));
                continue;
            }

            throw new SpdxExpressionSyntaxException(
                    "Unexpected character '" + c + "'", expression, pos);
        }

        tokens.add(new SpdxToken(SpdxTokenType.EOF, "", length));
        return tokens;
    }

    private static SpdxTokenType keywordOrIdentifier(String text) {
        switch (text) {
            case AND_KEYWORD:
                return SpdxTokenType.AND;
            case OR_KEYWORD:
                return SpdxTokenType.OR;
            case WITH_KEYWORD:
                return SpdxTokenType.WITH;
            default:
                return SpdxTokenType.IDENTIFIER;
        }
    }

    private static boolean isIdentifierChar(char c) {
        return Character.isLetterOrDigit(c) || c == '.' || c == '-';
    }
}
