package com.github.curiousoddman.llcc.maven;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 0 smoke test: confirms the module compiles and JUnit 5 + AssertJ run
 * under Maven Surefire. Replaced by real maven-plugin-testing-harness
 * integration tests in Phase 13 of steps.md.
 */
class CheckLicensesMojoTest {

    @Test
    void mojoClassExists() {
        assertThat(CheckLicensesMojo.class).isNotNull();
    }
}
