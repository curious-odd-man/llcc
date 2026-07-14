package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.resolution.DependencyResolutionRequest;
import com.github.curiousoddman.llc.core.resolution.DependencyResolver;
import org.apache.maven.project.MavenProject;

import java.util.List;
import java.util.Objects;

/**
 * Maven adapter for {@link DependencyResolver} (requirements.md §6.1,
 * §6.8).
 *
 * <p>Phase 5 stub — holds the {@link MavenProject} it will need, but
 * doesn't resolve anything yet. Walking the resolved artifact graph (direct
 * + transitive, via the Maven dependency resolution APIs), mapping onto
 * {@link Dependency}, and applying
 * {@link DependencyResolutionRequest#includes} scope filtering is
 * implemented in Phase 7 of steps.md.
 */
public final class MavenDependencyResolver implements DependencyResolver {

    private final MavenProject mavenProject;

    public MavenDependencyResolver(MavenProject mavenProject) {
        this.mavenProject = Objects.requireNonNull(mavenProject, "mavenProject must not be null");
    }

    @Override
    public List<Dependency> resolveDependencies(DependencyResolutionRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        throw new UnsupportedOperationException(
                "Maven dependency graph resolution is implemented in Phase 7 of steps.md.");
    }
}
