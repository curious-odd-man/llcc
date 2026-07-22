package com.github.curiousoddman.llcc.core.spdx;

import java.util.List;

/**
 * Recursive-descent parser for SPDX license expressions (steps.md Phase 2),
 * following the {@code license-expression} grammar from the SPDX
 * specification Annex D:
 *
 * <pre>
 * license-expression  := simple-expression
 *                       | simple-expression "WITH" license-exception-id
 *                       | compound-expression "AND" compound-expression
 *                       | compound-expression "OR" compound-expression
 *                       | "(" license-expression ")"
 * simple-expression    := license-id | license-id"+" | license-ref
 * </pre>
 *
 * <p>Precedence, tightest to loosest: identifier/parentheses, {@code WITH},
 * {@code AND}, {@code OR}. All operators are left-associative.
 *
 * <p>Not supported in v1 (would throw {@link SpdxExpressionSyntaxException}
 * or simply never match): {@code DocumentRef-} qualified license refs, and
 * the deprecated bare {@code +} grammar variants outside a trailing suffix.
 * These aren't needed for the license strings dependency manifests actually
 * emit in practice (prompt1.md Section 5).
 */
public final class DefaultSpdxExpressionParser implements SpdxExpressionParser {

    @Override
    public SpdxExpression parse(String expression) {
        if (expression == null) {
            throw new NullPointerException("expression must not be null");
        }
        if (expression.trim()
                      .isEmpty()) {
            throw new SpdxExpressionSyntaxException("Expression must not be blank", expression, 0);
        }

        List<SpdxToken> tokens = SpdxTokenizer.tokenize(expression);
        State           state  = new State(expression, tokens);
        SpdxExpression  result = state.parseOr();
        state.expect(SpdxTokenType.EOF, "end of expression");
        return result;
    }

    /**
     * Mutable cursor over the token stream for a single {@link #parse}
     * call. Kept as a private inner class rather than instance fields on
     * the parser itself so a single {@link DefaultSpdxExpressionParser}
     * instance is safe to share and reuse concurrently.
     */
    private static final class State {

        private final String          expression;
        private final List<SpdxToken> tokens;
        private       int             index;

        private State(String expression, List<SpdxToken> tokens) {
            this.expression = expression;
            this.tokens = tokens;
        }

        // license-expression := compound-and ("OR" compound-and)*
        private SpdxExpression parseOr() {
            SpdxExpression left = parseAnd();
            while (peek().getType() == SpdxTokenType.OR) {
                advance();
                SpdxExpression right = parseAnd();
                left = new OrExpression(left, right);
            }
            return left;
        }

        // compound-and := with-expression ("AND" with-expression)*
        private SpdxExpression parseAnd() {
            SpdxExpression left = parseWith();
            while (peek().getType() == SpdxTokenType.AND) {
                advance();
                SpdxExpression right = parseWith();
                left = new AndExpression(left, right);
            }
            return left;
        }

        // with-expression := primary ("WITH" identifier)?
        private SpdxExpression parseWith() {
            SpdxExpression primary = parsePrimary();
            if (peek().getType() == SpdxTokenType.WITH) {
                SpdxToken withToken = advance();
                if (!(primary instanceof LicenseIdExpression)) {
                    throw new SpdxExpressionSyntaxException(
                            "WITH must directly follow a single license id, not a compound expression",
                            expression, withToken.getPosition());
                }
                SpdxToken exceptionToken = expect(SpdxTokenType.IDENTIFIER, "an exception id");
                if (exceptionToken.getText()
                                  .endsWith("+")) {
                    throw new SpdxExpressionSyntaxException(
                            "The '+' or-later suffix is not allowed on an exception id",
                            expression, exceptionToken.getPosition());
                }
                return new WithExpression((LicenseIdExpression) primary, exceptionToken.getText());
            }
            return primary;
        }

        // primary := identifier | "(" license-expression ")"
        private SpdxExpression parsePrimary() {
            SpdxToken token = peek();
            if (token.getType() == SpdxTokenType.LPAREN) {
                advance();
                SpdxExpression inner = parseOr();
                expect(SpdxTokenType.RPAREN, "')'");
                return inner;
            }
            if (token.getType() == SpdxTokenType.IDENTIFIER) {
                advance();
                return toLicenseId(token);
            }
            throw new SpdxExpressionSyntaxException(
                    "Expected a license id or '(' but found " + describe(token),
                    expression, token.getPosition());
        }

        private LicenseIdExpression toLicenseId(SpdxToken token) {
            String  text       = token.getText();
            boolean orLater    = text.endsWith("+");
            String  identifier = orLater ? text.substring(0, text.length() - 1) : text;
            if (orLater && identifier.startsWith("LicenseRef-")) {
                throw new SpdxExpressionSyntaxException(
                        "The '+' or-later suffix is not allowed on a LicenseRef- id",
                        expression, token.getPosition());
            }
            return new LicenseIdExpression(identifier, orLater);
        }

        private SpdxToken peek() {
            return tokens.get(index);
        }

        private SpdxToken advance() {
            SpdxToken token = tokens.get(index);
            if (token.getType() != SpdxTokenType.EOF) {
                index++;
            }
            return token;
        }

        private SpdxToken expect(SpdxTokenType type, String describedExpectation) {
            SpdxToken token = peek();
            if (token.getType() != type) {
                throw new SpdxExpressionSyntaxException(
                        "Expected " + describedExpectation + " but found " + describe(token),
                        expression, token.getPosition());
            }
            return advance();
        }

        private String describe(SpdxToken token) {
            return token.getType() == SpdxTokenType.EOF
                    ? "end of expression"
                    : "'" + token.getText() + "'";
        }
    }
}
