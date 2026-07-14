package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.resolution.DependencyResolutionRequest;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Phase 5 stub test: confirms the adapter wires up the {@link Project}
 * dependency and honors the {@code DependencyResolver} contract's null
 * checks, without yet doing any real resolution (Phase 6).
 */
class GradleDependencyResolverTest {

    @Test
    void constructorRejectsNullProject() {
        assertThatThrownBy(() -> new GradleDependencyResolver(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void resolveDependenciesIsNotYetImplemented() {
        Project project = ProjectBuilder.builder().build();
        GradleDependencyResolver resolver = new GradleDependencyResolver(project);

        assertThatThrownBy(() -> resolver.resolveDependencies(DependencyResolutionRequest.allScopes()))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("Phase 6");
    }

    @Test
    void resolveDependenciesRejectsNullRequest() {
        Project project = ProjectBuilder.builder().build();
        GradleDependencyResolver resolver = new GradleDependencyResolver(project);

        assertThatThrownBy(() -> resolver.resolveDependencies(null))
                .isInstanceOf(NullPointerException.class);
    }
}
