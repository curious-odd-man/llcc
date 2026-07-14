package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.resolution.DependencyResolutionRequest;
import com.github.curiousoddman.llc.core.resolution.DependencyResolver;
import org.gradle.api.Project;

import java.util.List;
import java.util.Objects;

/**
 * Gradle adapter for {@link DependencyResolver} (requirements.md §6.1,
 * §6.8).
 *
 * <p>Phase 5 stub — holds the {@link Project} it will need, but doesn't
 * resolve anything yet. Walking {@code project.getConfigurations()},
 * mapping resolved/unresolved dependencies onto {@link Dependency}, and
 * applying {@link DependencyResolutionRequest#includes} scope filtering is
 * implemented in Phase 6 of steps.md.
 */
public final class GradleDependencyResolver implements DependencyResolver {

    private final Project project;

    public GradleDependencyResolver(Project project) {
        this.project = Objects.requireNonNull(project, "project must not be null");
    }

    @Override
    public List<Dependency> resolveDependencies(DependencyResolutionRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        throw new UnsupportedOperationException(
                "Gradle dependency graph resolution is implemented in Phase 6 of steps.md.");
    }
}
