package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.resolution.DependencyResolutionRequest;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Phase 5 stub test: confirms the adapter wires up the {@link MavenProject}
 * dependency and honors the {@code DependencyResolver} contract's null
 * checks, without yet doing any real resolution (Phase 7).
 */
class MavenDependencyResolverTest {

    @Test
    void constructorRejectsNullMavenProject() {
        assertThatThrownBy(() -> new MavenDependencyResolver(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void resolveDependenciesIsNotYetImplemented() {
        MavenDependencyResolver resolver = new MavenDependencyResolver(new MavenProject());

        assertThatThrownBy(() -> resolver.resolveDependencies(DependencyResolutionRequest.allScopes()))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("Phase 7");
    }

    @Test
    void resolveDependenciesRejectsNullRequest() {
        MavenDependencyResolver resolver = new MavenDependencyResolver(new MavenProject());

        assertThatThrownBy(() -> resolver.resolveDependencies(null))
                .isInstanceOf(NullPointerException.class);
    }
}
