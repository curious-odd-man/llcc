package com.github.curiousoddman.llc.core.spdx;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 0 smoke test: confirms the module compiles, JUnit 5 + AssertJ run,
 * and the Java 11 toolchain is wired correctly.
 *
 * <p>Replaced by real grammar tests in Phase 2 of steps.md.
 */
class SpdxExpressionParserSmokeTest {

    @Test
    void moduleCompilesAndTestsRun() {
        assertThat(com.github.curiousoddman.llc.core.spdx.SpdxExpressionParser.class.isInterface()).isTrue();
    }
}
