package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.fixtures.FixtureDependencies;
import com.github.curiousoddman.llcc.core.fixtures.FixtureDependency;
import com.github.curiousoddman.llcc.core.fixtures.FixturePolicy;
import com.github.curiousoddman.llcc.core.fixtures.FixtureRepositoryBuilder;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.artifact.versioning.VersionRange;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus.FAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test for {@link CheckLicensesMojo} against the shared fixture roster
 * (steps.md Phase 13 "Maven integration"; prompt1.md Section 10 "same fixture-based approach").
 *
 * <p>{@code CheckLicensesMojo} has no {@code @Component} fields (see
 * {@link MavenLicenseDiscoveryContextFactory}'s javadoc for why the local-repo sibling-file
 * heuristic avoids needing one), so this constructs it directly and sets its {@code @Parameter}
 * fields via reflection rather than going through the full {@code maven-plugin-testing-harness}
 * {@code AbstractMojoTestCase} apparatus (which targets JUnit 3/4, not this project's JUnit 5
 * suite) — a real end-to-end run of the actual Mojo class, just without the container plumbing
 * this Mojo doesn't need.
 *
 * <p>Both this test and {@code CheckLicensesTaskFunctionalTest} (gradle-plugin) assert against the
 * exact same {@link FixtureDependencies} constants, which is what makes passing both suites a
 * genuine cross-tool parity guarantee rather than two independently-invented expectations.
 */
class CheckLicensesMojoFixtureIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void everyFixtureExceptTheDeniedOneAllowsTheBuildToSucceedAndWritesReports() throws Exception {
        List<FixtureDependency> fixtures = FixtureDependencies.ALL.stream()
                                                                  .filter(fixture -> fixture.getExpectedStatus() != FAIL)
                                                                  .collect(Collectors.toList());

        Path              outputDirectory = tempDir.resolve("reports");
        CheckLicensesMojo mojo            = buildMojo(fixtures, List.of("json"), outputDirectory);

        mojo.execute(); // must not throw: only a FAIL-status dependency fails the build

        Path jsonReport = outputDirectory.resolve("license-report.json");
        assertThat(jsonReport).exists();
        String json = Files.readString(jsonReport)
                           .replaceAll("\\s+", "");
        // Overall status is the most severe status present — WARN_LIB (WARNING) outranks
        // UNKNOWN_LIB (UNKNOWN) and everything else here is PASS, so it's WARNING, not PASS.
        assertThat(json).contains("\"status\":\"WARNING\"");
        assertThat(json).doesNotContain("\"status\":\"FAIL\"");
        for (FixtureDependency fixture : fixtures) {
            assertThat(json).contains(fixture.getCoordinates()
                                             .toGav());
        }
    }

    @Test
    void theDeniedFixtureFailsTheBuildButStillWritesReports() throws Exception {
        Path              outputDirectory = tempDir.resolve("reports");
        CheckLicensesMojo mojo            = buildMojo(FixtureDependencies.ALL, List.of("json"), outputDirectory);

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("disallowed license");

        // Reports are written before the failure is raised, so CI can still publish them.
        assertThat(outputDirectory.resolve("license-report.json")).exists();
    }

    @Test
    void skipParameterBypassesEvaluationEntirely() throws Exception {
        CheckLicensesMojo mojo = buildMojo(FixtureDependencies.ALL, List.of(), tempDir.resolve("reports"));
        setField(mojo, "skip", true);

        mojo.execute(); // must not throw, even though the roster includes a denied fixture

        assertThat(tempDir.resolve("reports")).doesNotExist();
    }

    private CheckLicensesMojo buildMojo(List<FixtureDependency> fixtures, List<String> reportFormats, Path outputDirectory)
            throws IOException, ReflectiveOperationException {
        Path         repositoryRoot = FixtureRepositoryBuilder.build(tempDir.resolve("repo"), fixtures);
        MavenProject project        = new MavenProject();
        project.setArtifacts(toArtifacts(fixtures, repositoryRoot));

        Path policyFile = tempDir.resolve("licenses.yml");
        Files.writeString(policyFile, FixturePolicy.YAML);

        CheckLicensesMojo mojo = new CheckLicensesMojo();
        setField(mojo, "project", project);
        setField(mojo, "policyFile", policyFile.toFile());
        setField(mojo, "failOnUnknown", false);
        setField(mojo, "includeScopes", List.of());
        setField(mojo, "excludeScopes", List.of());
        setField(mojo, "reportFormats", reportFormats);
        setField(mojo, "outputDirectory", outputDirectory.toFile());
        setField(mojo, "skip", false);
        return mojo;
    }

    private Set<Artifact> toArtifacts(List<FixtureDependency> fixtures, Path repositoryRoot) {
        Set<Artifact> artifacts = new LinkedHashSet<>();
        for (FixtureDependency fixture : fixtures) {
            String baseName = fixture.getCoordinates()
                                     .getArtifactId() + "-" + fixture.getCoordinates()
                                                                     .getVersion();
            Path jarFile = repositoryRoot
                    .resolve(fixture.getCoordinates()
                                    .getGroupId()
                                    .replace('.', '/'))
                    .resolve(fixture.getCoordinates()
                                    .getArtifactId())
                    .resolve(fixture.getCoordinates()
                                    .getVersion())
                    .resolve(baseName + ".jar");

            Artifact artifact = new DefaultArtifact(
                    fixture.getCoordinates()
                           .getGroupId(),
                    fixture.getCoordinates()
                           .getArtifactId(),
                    VersionRange.createFromVersion(fixture.getCoordinates()
                                                          .getVersion()),
                    Artifact.SCOPE_COMPILE,
                    "jar",
                    null,
                    new DefaultArtifactHandler("jar"));
            artifact.setFile(jarFile.toFile());
            artifacts.add(artifact);
        }
        return artifacts;
    }

    private static void setField(Object target, String fieldName, Object value) throws ReflectiveOperationException {
        Field field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Field findField(Class<?> type, String fieldName) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fieldName + " on " + type);
    }
}
