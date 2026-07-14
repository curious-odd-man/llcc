package com.github.curiousoddman.llc.core.resolution;

import com.github.curiousoddman.llc.core.dependency.Dependency;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * A {@link DependencyResolver} backed by a fixed, pre-supplied list of
 * {@link Dependency} rather than a real build tool graph.
 *
 * <p>Not a "stub" in the sense of doing nothing — it applies
 * {@link DependencyResolutionRequest#includes} scope filtering exactly like
 * a real adapter would, which makes it a useful reference implementation
 * of that shared filtering contract. Intended for:
 * <ul>
 *     <li>Unit tests of anything downstream of resolution (evaluation,
 *     reporting) that shouldn't need a real Gradle/Maven project to run</li>
 *     <li>Phase 12 test fixtures, once a fixture dependency set exists</li>
 * </ul>
 */
public final class StaticDependencyResolver implements DependencyResolver {

    private final List<Dependency> dependencies;

    public StaticDependencyResolver(List<Dependency> dependencies) {
        Objects.requireNonNull(dependencies, "dependencies must not be null");
        this.dependencies = Collections.unmodifiableList(new ArrayList<>(dependencies));
    }

    @Override
    public List<Dependency> resolveDependencies(DependencyResolutionRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        return dependencies.stream()
                .filter(dependency -> request.includes(dependency.getScope()))
                .collect(Collectors.toList());
    }
}
