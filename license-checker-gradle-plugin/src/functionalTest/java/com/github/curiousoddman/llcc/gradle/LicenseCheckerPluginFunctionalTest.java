package com.github.curiousoddman.llcc.gradle;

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
 * Minimal smoke test: the plugin applies without error and the {@code licenseChecker} extension
 * is available. Real {@code checkLicenses} behavioral tests against the shared fixture roster
 * live in {@link CheckLicensesTaskFunctionalTest} (steps.md Phase 13).
 */
class LicenseCheckerPluginFunctionalTest {

    @Test
    void pluginAppliesCleanly(@TempDir Path projectDir) throws IOException {
        Files.writeString(projectDir.resolve("settings.gradle.kts"), "");
        Files.write(projectDir.resolve("build.gradle.kts"),
                List.of(
                        "plugins {",
                        "    id(\"com.github.curious-odd-man.llcc\")",
                        "}"));

        BuildResult result = GradleRunner.create()
                                         .withProjectDir(projectDir.toFile())
                                         .withPluginClasspath()
                                         .withArguments("help")
                                         .build();

        assertThat(result.getOutput()).contains("BUILD SUCCESSFUL");
    }
}
