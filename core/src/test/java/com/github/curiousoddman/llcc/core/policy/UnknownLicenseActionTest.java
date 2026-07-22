package com.github.curiousoddman.llcc.core.policy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnknownLicenseActionTest {

    @ParameterizedTest
    @CsvSource({
            "fail, FAIL",
            "FAIL, FAIL",
            "Fail, FAIL",
            "warn, WARN",
            "allow, ALLOW",
            "pass, ALLOW",
            "unknown, UNKNOWN",
            "ignore, UNKNOWN",
            " fail , FAIL"
    })
    void parsesRecognizedValues(String raw, UnknownLicenseAction expected) {
        assertThat(UnknownLicenseAction.fromYaml(raw)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"deny", "block", "", "  "})
    void rejectsUnrecognizedValues(String raw) {
        assertThatThrownBy(() -> UnknownLicenseAction.fromYaml(raw))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fail, warn, allow, unknown");
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> UnknownLicenseAction.fromYaml(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
