package com.github.curiousoddman.llcc.core.spdx;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpdxTokenizerTest {

    @Test
    void tokenizesSingleIdentifier() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("Apache-2.0");

        assertThat(tokens).hasSize(2);
        assertThat(tokens.get(0)
                         .getType()).isEqualTo(SpdxTokenType.IDENTIFIER);
        assertThat(tokens.get(0)
                         .getText()).isEqualTo("Apache-2.0");
        assertThat(tokens.get(1)
                         .getType()).isEqualTo(SpdxTokenType.EOF);
    }

    @Test
    void tokenizesOrLaterSuffixAsPartOfIdentifierToken() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("GPL-2.0+");

        assertThat(tokens.get(0)
                         .getType()).isEqualTo(SpdxTokenType.IDENTIFIER);
        assertThat(tokens.get(0)
                         .getText()).isEqualTo("GPL-2.0+");
    }

    @ParameterizedTest
    @CsvSource({
            "AND, AND",
            "OR, OR",
            "WITH, WITH"
    })
    void recognizesUpperCaseKeywords(String text, SpdxTokenType expectedType) {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize(text);

        assertThat(tokens.get(0)
                         .getType()).isEqualTo(expectedType);
    }

    @ParameterizedTest
    @CsvSource({"and", "or", "with", "And", "Or", "With"})
    void keywordsAreCaseSensitiveSoOtherCasingsLexAsIdentifiers(String text) {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize(text);

        assertThat(tokens.get(0)
                         .getType()).isEqualTo(SpdxTokenType.IDENTIFIER);
        assertThat(tokens.get(0)
                         .getText()).isEqualTo(text);
    }

    @Test
    void tokenizesParentheses() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("(MIT)");

        assertThat(tokens).extracting(SpdxToken::getType)
                          .containsExactly(
                                  SpdxTokenType.LPAREN, SpdxTokenType.IDENTIFIER, SpdxTokenType.RPAREN, SpdxTokenType.EOF
                          );
    }

    @Test
    void tokenizesFullExpressionWithWhitespaceVariations() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("(MIT OR  Apache-2.0)   AND\tGPL-2.0+ WITH Classpath-exception-2.0");

        assertThat(tokens).extracting(SpdxToken::getType)
                          .containsExactly(
                                  SpdxTokenType.LPAREN,
                                  SpdxTokenType.IDENTIFIER,
                                  SpdxTokenType.OR,
                                  SpdxTokenType.IDENTIFIER,
                                  SpdxTokenType.RPAREN,
                                  SpdxTokenType.AND,
                                  SpdxTokenType.IDENTIFIER,
                                  SpdxTokenType.WITH,
                                  SpdxTokenType.IDENTIFIER,
                                  SpdxTokenType.EOF
                          );
    }

    @Test
    void tokenizesLicenseRefIdentifier() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("LicenseRef-my-company-license");

        assertThat(tokens.get(0)
                         .getType()).isEqualTo(SpdxTokenType.IDENTIFIER);
        assertThat(tokens.get(0)
                         .getText()).isEqualTo("LicenseRef-my-company-license");
    }

    @Test
    void tracksTokenPositionsForErrorReporting() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("MIT AND Apache-2.0");

        assertThat(tokens.get(0)
                         .getPosition()).isEqualTo(0);
        assertThat(tokens.get(1)
                         .getPosition()).isEqualTo(4);
        assertThat(tokens.get(2)
                         .getPosition()).isEqualTo(8);
    }

    @Test
    void rejectsDisallowedCharacterWithPosition() {
        assertThatThrownBy(() -> SpdxTokenizer.tokenize("MIT_2.0"))
                .isInstanceOf(SpdxExpressionSyntaxException.class)
                .satisfies(e -> assertThat(((SpdxExpressionSyntaxException) e).getPosition()).isEqualTo(3));
    }

    @Test
    void rejectsDisallowedCharacterLikeAsterisk() {
        assertThatThrownBy(() -> SpdxTokenizer.tokenize("MIT*Apache"))
                .isInstanceOf(SpdxExpressionSyntaxException.class);
    }

    @Test
    void emptyStringTokenizesToJustEof() {
        List<SpdxToken> tokens = SpdxTokenizer.tokenize("");

        assertThat(tokens).extracting(SpdxToken::getType)
                          .containsExactly(SpdxTokenType.EOF);
    }
}
