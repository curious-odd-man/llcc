package com.github.curiousoddman.llcc.core.spdx;

/**
 * Thrown by {@link SpdxTokenizer} or {@link SpdxExpressionParser} when the
 * input is not a syntactically valid SPDX license expression.
 *
 * <p>Unchecked, since a malformed policy YAML or a malformed license string
 * discovered on a dependency is a configuration/data problem the caller
 * should surface directly (report as UNKNOWN or fail the config load),
 * not a recoverable condition every call site needs to declare.
 */
public class SpdxExpressionSyntaxException extends RuntimeException {

    private final String expression;
    private final int    position;

    public SpdxExpressionSyntaxException(String message, String expression, int position) {
        super(message + " (position " + position + " in \"" + expression + "\")");
        this.expression = expression;
        this.position = position;
    }

    /**
     * The full expression string that failed to parse.
     */
    public String getExpression() {
        return expression;
    }

    /**
     * Zero-based offset into {@link #getExpression()} where the problem was
     * detected.
     */
    public int getPosition() {
        return position;
    }
}
