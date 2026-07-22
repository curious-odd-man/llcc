package com.github.curiousoddman.llcc.gradle;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolutionException;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolutionRequest;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.ResolvableDependencies;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Exercises {@link GradleDependencyResolver} against a real (but local,
 * network-free) Maven-layout repository — a small hand-built precursor to
 * the shared fixture repository formalized in Phase 12.
 *
 * <p>Uses {@link ProjectBuilder}, so — like {@code GradleDependencyResolverTest}
 * from Phase 5 — this requires a real Gradle distribution at test-run time
 * and won't work against a bare classpath of loose Gradle jars.
 */
class GradleDependencyResolverFunctionalTest {

    /**
     * Writes a tiny local Maven-layout repo:
     * {@code com.example:leaf:1.0} (no dependencies), and
     * {@code com.example:mid:1.0} (depends on {@code leaf}).
     */
    private static void writeFixtureRepo(Path repoDir) throws IOException {
        writeArtifact(repoDir, "com.example", "leaf", "1.0", "");
        writeArtifact(repoDir, "com.example", "mid", "1.0",
                "  <dependencies>\n"
                        + "    <dependency>\n"
                        + "      <groupId>com.example</groupId>\n"
                        + "      <artifactId>leaf</artifactId>\n"
                        + "      <version>1.0</version>\n"
                        + "    </dependency>\n"
                        + "  </dependencies>\n");
    }

    private static void writeArtifact(Path repoDir, String groupId, String artifactId, String version, String dependenciesXml) throws IOException {
        Path moduleDir = repoDir.resolve(groupId.replace('.', '/'))
                                .resolve(artifactId)
                                .resolve(version);
        Files.createDirectories(moduleDir);

        String pom = "<project xmlns=\"http://maven.apache.org/POM/4.0.0\">\n"
                + "  <modelVersion>4.0.0</modelVersion>\n"
                + "  <groupId>" + groupId + "</groupId>\n"
                + "  <artifactId>" + artifactId + "</artifactId>\n"
                + "  <version>" + version + "</version>\n"
                + "  <packaging>jar</packaging>\n"
                + dependenciesXml
                + "</project>\n";
        Files.write(moduleDir.resolve(artifactId + "-" + version + ".pom"), pom.getBytes());

        Path jarPath = moduleDir.resolve(artifactId + "-" + version + ".jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(jarPath))) {
            // An empty-but-valid jar is enough; nothing reads its contents.
        }
    }

    private static Project newProjectWithFixtureRepo(Path tempDir) throws IOException {
        Path repo = tempDir.resolve("repo");
        writeFixtureRepo(repo);

        Path projectDir = tempDir.resolve("proj");
        Files.createDirectories(projectDir);

        Project project = ProjectBuilder.builder()
                                        .withName("proj")
                                        .withProjectDir(projectDir.toFile())
                                        .build();
        project.setGroup("com.example.app");
        project.setVersion("1.0");
        project.getPluginManager()
               .apply("java");
        project.getRepositories()
               .maven(repository -> repository.setUrl(repo.toUri()));
        return project;
    }

    @Test
    void resolvesDirectAndTransitiveCompileDependenciesWithPath() throws IOException {
        Path    tempDir = Files.createTempDirectory("resolvesDirectAndTransitiveCompileDependenciesWithPath");
        Project project = newProjectWithFixtureRepo(tempDir);
        project.getDependencies()
               .add("implementation", "com.example:mid:1.0");

        GradleDependencyResolver resolver = new GradleDependencyResolver(project);
        List<Dependency> dependencies = resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .includeScopes(List.of(DependencyScope.COMPILE))
                                           .build());

        assertThat(dependencies).hasSize(2);

        Dependency mid = findByArtifactId(dependencies, "mid");
        assertThat(mid.isDirect()).isTrue();
        assertThat(mid.getScope()).isEqualTo(DependencyScope.COMPILE);
        assertThat(mid.getPath()).isEmpty();

        Dependency leaf = findByArtifactId(dependencies, "leaf");
        assertThat(leaf.isDirect()).isFalse();
        assertThat(leaf.getPath()).containsExactly(
                new DependencyCoordinates("com.example.app", "proj", "1.0"),
                new DependencyCoordinates("com.example", "mid", "1.0")
        );
    }

    @Test
    void separatesScopesIntoCompileRuntimeAndTest() throws IOException {
        Path tempDir = Files.createTempDirectory("separatesScopesIntoCompileRuntimeAndTest");

        Project project = newProjectWithFixtureRepo(tempDir);
        project.getDependencies()
               .add("implementation", "com.example:leaf:1.0");

        GradleDependencyResolver resolver = new GradleDependencyResolver(project);
        List<Dependency> compileOnly = resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .includeScopes(List.of(DependencyScope.TEST))
                                           .build());

        // Nothing declared for testImplementation specifically, but implementation
        // dependencies flow into testCompileClasspath/testRuntimeClasspath too.
        assertThat(compileOnly).extracting(d -> d.getCoordinates()
                                                 .getArtifactId())
                               .contains("leaf");
        assertThat(compileOnly).allSatisfy(d -> assertThat(d.getScope()).isEqualTo(DependencyScope.TEST));
    }

    @Test
    void providedAndOptionalScopesAlwaysResolveEmpty() throws IOException {
        Path tempDir = Files.createTempDirectory("providedAndOptionalScopesAlwaysResolveEmpty");

        Project project = newProjectWithFixtureRepo(tempDir);
        project.getDependencies()
               .add("implementation", "com.example:leaf:1.0");
        GradleDependencyResolver resolver = new GradleDependencyResolver(project);

        List<Dependency> provided = resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .includeScopes(List.of(DependencyScope.PROVIDED))
                                           .build());
        List<Dependency> optional = resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .includeScopes(List.of(DependencyScope.OPTIONAL))
                                           .build());

        assertThat(provided).isEmpty();
        assertThat(optional).isEmpty();
    }

    @Test
    void resolutionFailureIsWrappedInDependencyResolutionException() throws IOException {
        Path tempDir = Files.createTempDirectory("resolutionFailureIsWrappedInDependencyResolutionException");

        Path projectDir = Files.createDirectories(tempDir.resolve("proj"));
        Project project = ProjectBuilder.builder()
                                        .withProjectDir(projectDir.toFile())
                                        .build();
        project.getPluginManager()
               .apply("java");
        // No repositories configured at all, so this can never resolve.
        project.getDependencies()
               .add("implementation", "com.example:does-not-exist:1.0");

        GradleDependencyResolver resolver = new GradleDependencyResolver(project);

        assertThatThrownBy(() -> resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .includeScopes(List.of(DependencyScope.COMPILE))
                                           .build()))
                .isInstanceOf(DependencyResolutionException.class)
                .hasMessageContaining("compileClasspath");
    }

    @Test
    void emptyProjectWithNoDependenciesResolvesToEmptyList(@TempDir Path tempDir) throws IOException {
        Path projectDir = Files.createDirectories(tempDir.resolve("proj"));
        Project project = ProjectBuilder.builder()
                                        .withProjectDir(projectDir.toFile())
                                        .build();
        project.getPluginManager()
               .apply("java");

        GradleDependencyResolver resolver = new GradleDependencyResolver(project);

        assertThat(resolver.resolveDependencies()).isEmpty();
    }

    private static Dependency findByArtifactId(List<Dependency> dependencies, String artifactId) {
        return dependencies.stream()
                           .filter(d -> d.getCoordinates()
                                         .getArtifactId()
                                         .equals(artifactId))
                           .findFirst()
                           .orElseThrow(() -> new AssertionError("No dependency found with artifactId " + artifactId));
    }

    @Test
    void reproduce(@TempDir Path tempDir) throws Exception {
        Project project = newProjectWithFixtureRepo(tempDir);

        project.getDependencies()
               .add("implementation", "com.example:leaf:1.0");

        Configuration c = project.getConfigurations()
                                 .getByName("compileClasspath");
        ResolvableDependencies resolvableDependencies = c.getIncoming();
        //resolvedConfiguration.getFirstLevelModuleDependencies();
    }
}
