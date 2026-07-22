package com.github.curiousoddman.llcc.core.spdx;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultSpdxExpressionParserTest {

    private final DefaultSpdxExpressionParser parser = new DefaultSpdxExpressionParser();

    // --- simple-expression -------------------------------------------------

    @Test
    void parsesSingleLicenseId() {
        SpdxExpression expr = parser.parse("Apache-2.0");

        assertThat(expr).isInstanceOf(LicenseIdExpression.class);
        LicenseIdExpression id = (LicenseIdExpression) expr;
        assertThat(id.getIdentifier()).isEqualTo("Apache-2.0");
        assertThat(id.isOrLater()).isFalse();
        assertThat(id.isLicenseRef()).isFalse();
    }

    @Test
    void parsesOrLaterSuffix() {
        LicenseIdExpression id = (LicenseIdExpression) parser.parse("GPL-2.0+");

        assertThat(id.getIdentifier()).isEqualTo("GPL-2.0");
        assertThat(id.isOrLater()).isTrue();
    }

    @Test
    void parsesLicenseRefIdentifier() {
        LicenseIdExpression id = (LicenseIdExpression) parser.parse("LicenseRef-my-company-license");

        assertThat(id.getIdentifier()).isEqualTo("LicenseRef-my-company-license");
        assertThat(id.isLicenseRef()).isTrue();
    }

    @Test
    void rejectsOrLaterSuffixOnLicenseRef() {
        assertThatThrownBy(() -> parser.parse("LicenseRef-foo+"))
                .isInstanceOf(SpdxExpressionSyntaxException.class)
                .hasMessageContaining("LicenseRef-");
    }

    // --- AND / OR ------------------------------------------------------------

    @Test
    void parsesAnd() {
        SpdxExpression expr = parser.parse("MIT AND Apache-2.0");

        assertThat(expr).isInstanceOf(AndExpression.class);
        AndExpression and = (AndExpression) expr;
        assertThat(and.getLeft()).isEqualTo(new LicenseIdExpression("MIT", false));
        assertThat(and.getRight()).isEqualTo(new LicenseIdExpression("Apache-2.0", false));
    }

    @Test
    void parsesOr() {
        SpdxExpression expr = parser.parse("MIT OR Apache-2.0");

        assertThat(expr).isInstanceOf(OrExpression.class);
        OrExpression or = (OrExpression) expr;
        assertThat(or.getLeft()).isEqualTo(new LicenseIdExpression("MIT", false));
        assertThat(or.getRight()).isEqualTo(new LicenseIdExpression("Apache-2.0", false));
    }

    @Test
    void andBindsTighterThanOr() {
        // "A OR B AND C" must parse as "A OR (B AND C)"
        SpdxExpression expr = parser.parse("MIT OR Apache-2.0 AND BSD-3-Clause");

        assertThat(expr).isInstanceOf(OrExpression.class);
        OrExpression or = (OrExpression) expr;
        assertThat(or.getLeft()).isEqualTo(new LicenseIdExpression("MIT", false));
        assertThat(or.getRight()).isInstanceOf(AndExpression.class);

        AndExpression and = (AndExpression) or.getRight();
        assertThat(and.getLeft()).isEqualTo(new LicenseIdExpression("Apache-2.0", false));
        assertThat(and.getRight()).isEqualTo(new LicenseIdExpression("BSD-3-Clause", false));
    }

    @Test
    void andIsLeftAssociative() {
        // "A AND B AND C" parses as "(A AND B) AND C"
        SpdxExpression expr = parser.parse("MIT AND Apache-2.0 AND BSD-3-Clause");

        assertThat(expr).isInstanceOf(AndExpression.class);
        AndExpression outer = (AndExpression) expr;
        assertThat(outer.getLeft()).isInstanceOf(AndExpression.class);
        assertThat(outer.getRight()).isEqualTo(new LicenseIdExpression("BSD-3-Clause", false));
    }

    // --- WITH ------------------------------------------------------------

    @Test
    void parsesWithException() {
        SpdxExpression expr = parser.parse("GPL-2.0-only WITH Classpath-exception-2.0");

        assertThat(expr).isInstanceOf(WithExpression.class);
        WithExpression with = (WithExpression) expr;
        assertThat(with.getLicense()).isEqualTo(new LicenseIdExpression("GPL-2.0-only", false));
        assertThat(with.getExceptionIdentifier()).isEqualTo("Classpath-exception-2.0");
    }

    @Test
    void parsesWithCombinedWithAndOr() {
        SpdxExpression expr = parser.parse("MIT OR GPL-2.0-only WITH Classpath-exception-2.0");

        assertThat(expr).isInstanceOf(OrExpression.class);
        OrExpression or = (OrExpression) expr;
        assertThat(or.getRight()).isInstanceOf(WithExpression.class);
    }

    @Test
    void rejectsWithAfterCompoundExpression() {
        assertThatThrownBy(() -> parser.parse("(MIT OR Apache-2.0) WITH Classpath-exception-2.0"))
                .isInstanceOf(SpdxExpressionSyntaxException.class)
                .hasMessageContaining("WITH");
    }

    @Test
    void rejectsOrLaterSuffixOnExceptionId() {
        assertThatThrownBy(() -> parser.parse("GPL-2.0-only WITH Classpath-exception-2.0+"))
                .isInstanceOf(SpdxExpressionSyntaxException.class)
                .hasMessageContaining("exception id");
    }

    // --- parentheses -------------------------------------------------------

    @Test
    void parenthesesOverridePrecedence() {
        // "(A OR B) AND C" - parens force OR to bind first
        SpdxExpression expr = parser.parse("(MIT OR Apache-2.0) AND BSD-3-Clause");

        assertThat(expr).isInstanceOf(AndExpression.class);
        AndExpression and = (AndExpression) expr;
        assertThat(and.getLeft()).isInstanceOf(OrExpression.class);
        assertThat(and.getRight()).isEqualTo(new LicenseIdExpression("BSD-3-Clause", false));
    }

    @Test
    void nestedParenthesesParseCorrectly() {
        SpdxExpression expr = parser.parse("((MIT))");

        assertThat(expr).isEqualTo(new LicenseIdExpression("MIT", false));
    }

    @Test
    void deeplyNestedMixedExpressionParses() {
        SpdxExpression expr = parser.parse("(MIT AND (Apache-2.0 OR BSD-3-Clause)) OR GPL-2.0+");

        assertThat(expr).isInstanceOf(OrExpression.class);
        OrExpression outer = (OrExpression) expr;
        assertThat(outer.getLeft()).isInstanceOf(AndExpression.class);
        assertThat(outer.getRight()).isEqualTo(new LicenseIdExpression("GPL-2.0", true));
    }

    // --- canonical round trip ----------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {
            "MIT",
            "GPL-2.0+",
            "LicenseRef-my-license",
            "MIT AND Apache-2.0",
            "MIT OR Apache-2.0",
            "MIT OR Apache-2.0 AND BSD-3-Clause",
            "(MIT OR Apache-2.0) AND BSD-3-Clause",
            "GPL-2.0-only WITH Classpath-exception-2.0",
            "MIT AND Apache-2.0 AND BSD-3-Clause"
    })
    void canonicalStringRoundTripsToAnEquivalentTree(String original) {
        SpdxExpression first    = parser.parse(original);
        SpdxExpression reparsed = parser.parse(first.toCanonicalString());

        assertThat(reparsed).isEqualTo(first);
    }

    @Test
    void canonicalStringAddsParensAroundOrNestedInAnd() {
        SpdxExpression expr = parser.parse("(MIT OR Apache-2.0) AND BSD-3-Clause");

        assertThat(expr.toCanonicalString()).isEqualTo("(MIT OR Apache-2.0) AND BSD-3-Clause");
    }

    @Test
    void canonicalStringOmitsRedundantParensAroundAndNestedInOr() {
        // Parens here are redundant since AND already binds tighter than OR.
        SpdxExpression expr = parser.parse("MIT OR (Apache-2.0 AND BSD-3-Clause)");

        assertThat(expr.toCanonicalString()).isEqualTo("MIT OR Apache-2.0 AND BSD-3-Clause");
    }

    // --- error handling ------------------------------------------------------

    @Test
    void rejectsBlankExpression() {
        assertThatThrownBy(() -> parser.parse(""))
                .isInstanceOf(SpdxExpressionSyntaxException.class);
        assertThatThrownBy(() -> parser.parse("   "))
                .isInstanceOf(SpdxExpressionSyntaxException.class);
    }

    @Test
    void rejectsNullExpression() {
        assertThatThrownBy(() -> parser.parse(null))
                .isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "(MIT",
            "MIT)",
            "((MIT)",
            "MIT AND",
            "AND MIT",
            "OR MIT",
            "MIT OR",
            "MIT WITH",
            "MIT AND OR Apache-2.0",
            "MIT Apache-2.0",
            "()"
    })
    void rejectsMalformedExpressions(String malformed) {
        assertThatThrownBy(() -> parser.parse(malformed))
                .isInstanceOf(SpdxExpressionSyntaxException.class);
    }

    @Test
    void rejectsTrailingTokensAfterAValidExpression() {
        assertThatThrownBy(() -> parser.parse("MIT Apache-2.0"))
                .isInstanceOf(SpdxExpressionSyntaxException.class)
                .hasMessageContaining("end of expression");
    }

    @Test
    void exceptionCarriesOriginalExpressionAndPosition() {
        assertThatThrownBy(() -> parser.parse("MIT AND"))
                .isInstanceOf(SpdxExpressionSyntaxException.class)
                .satisfies(e -> {
                    SpdxExpressionSyntaxException ex = (SpdxExpressionSyntaxException) e;
                    assertThat(ex.getExpression()).isEqualTo("MIT AND");
                    assertThat(ex.getPosition()).isEqualTo(7);
                });
    }
}
