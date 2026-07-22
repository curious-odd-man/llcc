package com.github.curiousoddman.llcc.core.dependency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DependencyScopeTest {

    @ParameterizedTest
    @CsvSource({
            "compile, COMPILE",
            "Runtime, RUNTIME",
            "TEST, TEST",
            "provided, PROVIDED",
            "Optional, OPTIONAL"
    })
    void parsesKnownConfigValuesCaseInsensitively(String raw, DependencyScope expected) {
        assertThat(DependencyScope.fromConfigValue(raw)).isEqualTo(expected);
    }

    @Test
    void rejectsUnknownScope() {
        assertThatThrownBy(() -> DependencyScope.fromConfigValue("system"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("system");
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> DependencyScope.fromConfigValue(null))
                .isInstanceOf(NullPointerException.class);
    }
}
