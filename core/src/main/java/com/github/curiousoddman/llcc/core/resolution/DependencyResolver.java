package com.github.curiousoddman.llcc.core.resolution;

import com.github.curiousoddman.llcc.core.dependency.Dependency;

import java.util.List;

/**
 * Resolves a project's dependency graph into the shared {@link Dependency}
 * model (requirements.md §6.1; steps.md Phase 5).
 *
 * <p>This is the seam between build-tool-specific dependency resolution and
 * the rest of the (build-tool-agnostic) engine: {@code core} defines this
 * interface and knows nothing about Gradle or Maven; {@code gradle-plugin}
 * and {@code maven-plugin} each provide an adapter that resolves the
 * project's real graph via the native build-tool API and maps it onto
 * {@link Dependency} (prompt1.md §3):
 * <ul>
 *     <li>Gradle: {@code GradleDependencyResolver} — implemented in Phase 6</li>
 *     <li>Maven: {@code MavenDependencyResolver} — implemented in Phase 7</li>
 * </ul>
 *
 * <p>Both adapters must apply {@link DependencyResolutionRequest#includes}
 * identically so that scope inclusion/exclusion behaves the same way
 * regardless of build tool (prompt1.md §9).
 */
public interface DependencyResolver {

    /**
     * Resolves the dependency graph, filtered per {@code request}.
     *
     * @throws DependencyResolutionException if the underlying build tool
     *                                       can't resolve its dependency
     *                                       graph
     */
    List<Dependency> resolveDependencies(DependencyResolutionRequest request);

    /**
     * Convenience for resolving with no scope filtering.
     */
    default List<Dependency> resolveDependencies() {
        return resolveDependencies(DependencyResolutionRequest.allScopes());
    }
}
