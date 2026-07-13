package com.github.curiousoddman.llc.gradle;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 0 smoke test: the plugin applies without error and the
 * {@code licenseChecker} extension is available. Replaced by real
 * {@code checkLicenses} behavioral tests in Phase 13 of steps.md.
 */
class LicenseCheckerPluginFunctionalTest {

    @Test
    void pluginAppliesCleanly(@TempDir Path projectDir) throws IOException {
        Files.writeString(projectDir.resolve("settings.gradle.kts"), "");
        Files.write(projectDir.resolve("build.gradle.kts"),
                List.of(
                        "plugins {",
                        "    id(\"com.github.curiousoddman.llc\")",
                        "}"));

        BuildResult result = GradleRunner.create()
                                         .withProjectDir(projectDir.toFile())
                                         .withPluginClasspath()
                                         .withArguments("help")
                                         .build();

        assertThat(result.getOutput()).contains("BUILD SUCCESSFUL");
    }
}
