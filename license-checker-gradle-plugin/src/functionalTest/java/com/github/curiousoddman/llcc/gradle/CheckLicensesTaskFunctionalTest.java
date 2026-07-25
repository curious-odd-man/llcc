package com.github.curiousoddman.llcc.gradle;

import com.github.curiousoddman.llcc.core.fixtures.FixtureDependencies;
import com.github.curiousoddman.llcc.core.fixtures.FixtureDependency;
import com.github.curiousoddman.llcc.core.fixtures.FixturePolicy;
import com.github.curiousoddman.llcc.core.fixtures.FixtureRepositoryBuilder;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus.FAIL;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gradle TestKit functional test running the real {@code checkLicenses} task against the shared
 * fixture roster (steps.md Phase 13 "Gradle TestKit").
 *
 * <p>Both this test and {@code CheckLicensesMojoFixtureIntegrationTest} (maven-plugin) assert
 * against the exact same {@link FixtureDependencies} constants and the exact same
 * {@link FixturePolicy} content, which is what makes passing both suites a genuine cross-tool
 * parity guarantee (steps.md Phase 13 "Cross-tool parity") rather than two independently-invented
 * expectations of what "correct" looks like.
 *
 * <p>{@code includeScopes = ["runtime"]} is set in every generated fixture project so each
 * fixture (declared via {@code implementation(...)}, which Gradle resolves into both
 * {@code compileClasspath} and {@code runtimeClasspath}) is evaluated exactly once — matching
 * the Maven test's one-artifact-one-scope model, so the two suites' expectations line up
 * precisely rather than differing by an incidental scope-duplication artifact of Gradle's
 * configuration model.
 */
class CheckLicensesTaskFunctionalTest {

    @Test
    void buildFailsWhenADeniedLicenseIsPresent(@TempDir Path projectDir) throws IOException {
        BuildResult result = runCheckLicenses(projectDir, FixtureDependencies.ALL, true);

        assertThat(result.getOutput()).contains("BUILD FAILED");
        assertThat(result.getOutput()).contains("License check failed");
        assertThat(result.getOutput())
                .contains(FixtureDependencies.GPL_VIA_LICENSE_FILE.getCoordinates()
                                                                  .toGav());

        Path jsonReport = projectDir.resolve("build/reports/license-checker/license-report.json");
        assertThat(jsonReport).exists();
    }

    @Test
    void buildSucceedsWhenNoDeniedLicenseIsPresent(@TempDir Path projectDir) throws IOException {
        List<FixtureDependency> fixtures = FixtureDependencies.ALL.stream()
                                                                  .filter(fixture -> fixture.getExpectedStatus() != FAIL)
                                                                  .collect(Collectors.toList());

        BuildResult result = runCheckLicenses(projectDir, fixtures, false);

        assertThat(result.getOutput()).contains("BUILD SUCCESSFUL");
        for (FixtureDependency fixture : fixtures) {
            assertThat(result.getOutput()).contains(fixture.getCoordinates()
                                                           .getArtifactId());
        }

        Path jsonReport = projectDir.resolve("build/reports/license-checker/license-report.json");
        assertThat(jsonReport).exists();
        String json = Files.readString(jsonReport)
                           .replaceAll("\\s+", "");
        for (FixtureDependency fixture : fixtures) {
            assertThat(json).contains(fixture.getCoordinates()
                                             .toGav());
        }
    }

    private BuildResult runCheckLicenses(Path projectDir, List<FixtureDependency> fixtures, boolean expectFailure)
            throws IOException {
        Path repositoryRoot = FixtureRepositoryBuilder.build(projectDir.resolve("fixture-repo"), fixtures);
        Files.writeString(projectDir.resolve("licenses.yml"), FixturePolicy.YAML);
        Files.writeString(projectDir.resolve("settings.gradle.kts"), "rootProject.name = \"fixture-project\"\n");
        Files.writeString(projectDir.resolve("build.gradle.kts"), buildScript(repositoryRoot, fixtures));

        GradleRunner runner = GradleRunner.create()
                                          .withProjectDir(projectDir.toFile())
                                          .withPluginClasspath()
                                          .withArguments("checkLicenses", "--stacktrace");

        return expectFailure ? runner.buildAndFail() : runner.build();
    }

    private String buildScript(Path repositoryRoot, List<FixtureDependency> fixtures) {
        StringBuilder script = new StringBuilder();
        script.append("plugins {\n")
              .append("    id(\"java\")\n")
              .append("    id(\"com.github.curious-odd-man.llcc\")\n")
              .append("}\n\n");
        script.append("repositories {\n")
              .append("    maven { url = uri(\"")
              .append(repositoryRoot.toUri())
              .append("\") }\n")
              .append("}\n\n");
        script.append("dependencies {\n");
        for (FixtureDependency fixture : fixtures) {
            script.append("    implementation(\"")
                  .append(fixture.getCoordinates()
                                 .toGav())
                  .append("\")\n");
        }
        script.append("}\n\n");
        script.append("licenseChecker {\n")
              .append("    policyFile.set(file(\"licenses.yml\"))\n")
              .append("    includeScopes.set(listOf(\"runtime\"))\n")
              .append("    reportFormats.set(listOf(\"json\"))\n")
              .append("}\n");
        return script.toString();
    }
}
