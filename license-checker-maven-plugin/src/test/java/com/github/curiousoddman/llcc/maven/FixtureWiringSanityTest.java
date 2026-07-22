package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.fixtures.FixtureDependencies;
import com.github.curiousoddman.llcc.core.fixtures.FixturePolicy;
import com.github.curiousoddman.llcc.core.fixtures.FixtureRepositoryBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Confirms this module can actually resolve and use {@code core}'s shared test fixtures
 * (steps.md Phase 12; wired via the {@code test-fixtures}-classifier dependency in pom.xml) — a
 * real starting point for Phase 13's Maven integration tests, not just a build-file dependency
 * declaration that's never exercised.
 */
class FixtureWiringSanityTest {

    @Test
    void canBuildAFixtureRepositoryAndReadTheSharedPolicy(@TempDir Path tempDir) throws IOException {
        Path repositoryRoot = FixtureRepositoryBuilder.build(tempDir);

        Path apacheLibJar = repositoryRoot
                .resolve("org/fixtures/apache-pom-lib/1.0.0/apache-pom-lib-1.0.0.jar");
        assertThat(apacheLibJar).exists();

        assertThat(FixturePolicy.YAML).contains("GPL-3.0-only");
        assertThat(FixtureDependencies.ALL).isNotEmpty();
    }
}
