package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolutionRequest;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MavenDependencyResolverTest {

    private static Artifact artifact(String groupId, String artifactId, String version, String scope) {
        return new DefaultArtifact(groupId, artifactId, version, scope, "jar", null, new DefaultArtifactHandler("jar"));
    }

    // --- constructor / null handling ---------------------------------------

    @Test
    void constructorRejectsNullMavenProject() {
        assertThatThrownBy(() -> new MavenDependencyResolver(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void resolveDependenciesRejectsNullRequest() {
        MavenDependencyResolver resolver = new MavenDependencyResolver(new MavenProject());

        assertThatThrownBy(() -> resolver.resolveDependencies(null))
                .isInstanceOf(NullPointerException.class);
    }

    // --- unresolved / empty artifacts -----------------------------------------

    @Test
    void freshMavenProjectWithNoResolutionResolvesToEmptyList() {
        // MavenProject#getArtifacts() defaults to an empty Set rather than null,
        // which is indistinguishable from "resolution never ran" — see the class
        // javadoc precondition note. This just documents that observable behavior.
        MavenProject            project  = new MavenProject();
        MavenDependencyResolver resolver = new MavenDependencyResolver(project);

        assertThat(resolver.resolveDependencies(DependencyResolutionRequest.allScopes())).isEmpty();
    }

    @Test
    void emptyArtifactSetResolvesToEmptyList() {
        MavenProject project = new MavenProject();
        project.setArtifacts(new LinkedHashSet<>());
        MavenDependencyResolver resolver = new MavenDependencyResolver(project);

        assertThat(resolver.resolveDependencies()).isEmpty();
    }

    // --- direct vs transitive, path -----------------------------------------

    @Test
    void directDependencyHasEmptyPath() {
        Artifact mid = artifact("com.example", "mid", "1.0", "compile");
        mid.setDependencyTrail(List.of(
                "com.example.app:app:jar:1.0",
                "com.example:mid:jar:1.0"
        ));

        MavenProject     project = projectWithArtifacts(mid);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result).hasSize(1);
        Dependency dependency = result.get(0);
        assertThat(dependency.isDirect()).isTrue();
        assertThat(dependency.getPath()).isEmpty();
        assertThat(dependency.getCoordinates()).isEqualTo(new DependencyCoordinates("com.example", "mid", "1.0"));
    }

    @Test
    void transitiveDependencyHasAncestryPath() {
        Artifact leaf = artifact("com.example", "leaf", "2.0", "compile");
        leaf.setDependencyTrail(List.of(
                "com.example.app:app:jar:1.0",
                "com.example:mid:jar:1.0",
                "com.example:leaf:jar:2.0"
        ));

        MavenProject     project = projectWithArtifacts(leaf);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result).hasSize(1);
        Dependency dependency = result.get(0);
        assertThat(dependency.isDirect()).isFalse();
        assertThat(dependency.getPath()).containsExactly(
                new DependencyCoordinates("com.example.app", "app", "1.0"),
                new DependencyCoordinates("com.example", "mid", "1.0")
        );
    }

    @Test
    void nullDependencyTrailIsTreatedAsDirectWithEmptyPath() {
        Artifact artifact = artifact("com.example", "mid", "1.0", "compile");
        // dependencyTrail left null (never set)

        MavenProject     project = projectWithArtifacts(artifact);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result).hasSize(1);
        assertThat(result.get(0)
                         .isDirect()).isTrue();
        assertThat(result.get(0)
                         .getPath()).isEmpty();
    }

    @Test
    void malformedTrailEntriesAreSkippedRatherThanFailing() {
        Artifact artifact = artifact("com.example", "leaf", "1.0", "compile");
        artifact.setDependencyTrail(List.of(
                "not-a-valid-trail-entry",
                "com.example:mid:jar:1.0",
                "com.example:leaf:jar:1.0"
        ));

        MavenProject     project = projectWithArtifacts(artifact);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result.get(0)
                         .getPath()).containsExactly(new DependencyCoordinates("com.example", "mid", "1.0"));
    }

    // --- scope mapping -----------------------------------------------------

    @Test
    void mapsStandardMavenScopes() {
        Artifact compile  = artifact("com.example", "compile-lib", "1.0", "compile");
        Artifact runtime  = artifact("com.example", "runtime-lib", "1.0", "runtime");
        Artifact test     = artifact("com.example", "test-lib", "1.0", "test");
        Artifact provided = artifact("com.example", "provided-lib", "1.0", "provided");

        MavenProject     project = projectWithArtifacts(compile, runtime, test, provided);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result).hasSize(4);
        assertThat(scopeOf(result, "compile-lib")).isEqualTo(DependencyScope.COMPILE);
        assertThat(scopeOf(result, "runtime-lib")).isEqualTo(DependencyScope.RUNTIME);
        assertThat(scopeOf(result, "test-lib")).isEqualTo(DependencyScope.TEST);
        assertThat(scopeOf(result, "provided-lib")).isEqualTo(DependencyScope.PROVIDED);
    }

    @Test
    void systemScopeArtifactsAreSkipped() {
        Artifact system = artifact("com.example", "system-lib", "1.0", "system");

        MavenProject     project = projectWithArtifacts(system);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result).isEmpty();
    }

    @Test
    void optionalArtifactIsClassifiedAsOptionalScopeRegardlessOfRawScope() {
        Artifact optionalCompile = artifact("com.example", "optional-lib", "1.0", "compile");
        optionalCompile.setOptional(true);

        MavenProject     project = projectWithArtifacts(optionalCompile);
        List<Dependency> result  = new MavenDependencyResolver(project).resolveDependencies();

        assertThat(result).hasSize(1);
        assertThat(result.get(0)
                         .getScope()).isEqualTo(DependencyScope.OPTIONAL);
    }

    // --- request-based scope filtering ---------------------------------------

    @Test
    void filtersByRequestedScopes() {
        Artifact compile = artifact("com.example", "compile-lib", "1.0", "compile");
        Artifact test    = artifact("com.example", "test-lib", "1.0", "test");

        MavenProject            project  = projectWithArtifacts(compile, test);
        MavenDependencyResolver resolver = new MavenDependencyResolver(project);

        List<Dependency> compileOnly = resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .includeScopes(List.of(DependencyScope.COMPILE))
                                           .build());

        assertThat(compileOnly).hasSize(1);
        assertThat(compileOnly.get(0)
                              .getCoordinates()
                              .getArtifactId()).isEqualTo("compile-lib");
    }

    @Test
    void excludeScopesWinsOverIncludeScopes() {
        Artifact                test     = artifact("com.example", "test-lib", "1.0", "test");
        MavenProject            project  = projectWithArtifacts(test);
        MavenDependencyResolver resolver = new MavenDependencyResolver(project);

        List<Dependency> result = resolver.resolveDependencies(
                DependencyResolutionRequest.builder()
                                           .excludeScopes(List.of(DependencyScope.TEST))
                                           .build());

        assertThat(result).isEmpty();
    }

    // --- helpers -------------------------------------------------------------

    private static MavenProject projectWithArtifacts(Artifact... artifacts) {
        MavenProject  project = new MavenProject();
        Set<Artifact> set     = new LinkedHashSet<>(List.of(artifacts));
        project.setArtifacts(set);
        return project;
    }

    private static DependencyScope scopeOf(List<Dependency> dependencies, String artifactId) {
        return dependencies.stream()
                           .filter(d -> d.getCoordinates()
                                         .getArtifactId()
                                         .equals(artifactId))
                           .findFirst()
                           .orElseThrow(() -> new AssertionError("No dependency with artifactId " + artifactId))
                           .getScope();
    }
}
