package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.resolution.DependencyResolutionException;
import com.github.curiousoddman.llc.core.resolution.DependencyResolutionRequest;
import com.github.curiousoddman.llc.core.resolution.DependencyResolver;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.ResolveException;
import org.gradle.api.artifacts.ResolvedDependency;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Gradle adapter for {@link DependencyResolver} (requirements.md §6.1,
 * §6.8; steps.md Phase 6).
 *
 * <p>Walks the project's resolvable classpath configurations via
 * {@link Configuration#getResolvedConfiguration()}, which already reflects
 * Gradle's own conflict resolution (the version each module actually
 * resolved to), and maps the resulting {@link ResolvedDependency} tree onto
 * {@link Dependency}, including a representative {@link Dependency#getPath()}
 * for transitive entries.
 *
 * <h2>Scope mapping</h2>
 * Gradle has no first-class equivalent of Maven's {@code provided} or
 * {@code optional} scopes — {@code compileOnly} is a non-resolvable "bucket"
 * configuration (its contents are folded into {@code compileClasspath}
 * alongside {@code implementation}/{@code api}, indistinguishably), and
 * Gradle has no {@code optional} concept at all. Rather than approximate
 * these incorrectly, {@link DependencyScope#PROVIDED} and
 * {@link DependencyScope#OPTIONAL} simply contribute no dependencies for
 * this adapter, even if requested via {@link DependencyResolutionRequest}:
 * <table>
 *   <caption>Scope to configuration mapping</caption>
 *   <tr><th>{@link DependencyScope}</th><th>Gradle configuration(s)</th></tr>
 *   <tr><td>{@code COMPILE}</td><td>{@code compileClasspath}</td></tr>
 *   <tr><td>{@code RUNTIME}</td><td>{@code runtimeClasspath}</td></tr>
 *   <tr><td>{@code TEST}</td><td>{@code testCompileClasspath}, {@code testRuntimeClasspath}</td></tr>
 *   <tr><td>{@code PROVIDED}</td><td>unsupported — always empty</td></tr>
 *   <tr><td>{@code OPTIONAL}</td><td>unsupported — always empty</td></tr>
 * </table>
 *
 * <p>A dependency's {@link Dependency#getExclusions()} is left empty for
 * this adapter: Gradle's per-dependency {@code ExcludeRule}s only carry
 * group/module (no version), which doesn't fit the full-GAV
 * {@link DependencyCoordinates} shape {@link Dependency#getExclusions()}
 * expects — populating it with partial, misleading coordinates would be
 * worse than leaving it empty.
 */
public final class GradleDependencyResolver implements DependencyResolver {

    private static final Map<DependencyScope, List<String>> SCOPE_CONFIGURATIONS = new EnumMap<>(DependencyScope.class);

    static {
        SCOPE_CONFIGURATIONS.put(DependencyScope.COMPILE, Collections.singletonList("compileClasspath"));
        SCOPE_CONFIGURATIONS.put(DependencyScope.RUNTIME, Collections.singletonList("runtimeClasspath"));
        SCOPE_CONFIGURATIONS.put(DependencyScope.TEST, java.util.Arrays.asList("testCompileClasspath", "testRuntimeClasspath"));
        // PROVIDED, OPTIONAL: intentionally absent — see class javadoc.
    }

    private final Project project;

    public GradleDependencyResolver(Project project) {
        this.project = Objects.requireNonNull(project, "project must not be null");
    }

    @Override
    public List<Dependency> resolveDependencies(DependencyResolutionRequest request) {
        Objects.requireNonNull(request, "request must not be null");

        DependencyCoordinates      root      = projectCoordinates();
        Map<ScopedKey, Dependency> collected = new LinkedHashMap<>();

        for (DependencyScope scope : DependencyScope.values()) {
            if (!request.includes(scope)) {
                continue;
            }
            List<String> configurationNames = SCOPE_CONFIGURATIONS.get(scope);
            if (configurationNames == null) {
                continue;
            }
            for (String configurationName : configurationNames) {
                Configuration configuration = project.getConfigurations()
                                                     .findByName(configurationName);
                if (configuration == null || !configuration.isCanBeResolved()) {
                    continue;
                }
                resolveConfiguration(configuration, scope, root, collected);
            }
        }

        return new ArrayList<>(collected.values());
    }

    private void resolveConfiguration(
            Configuration configuration, DependencyScope scope, DependencyCoordinates root, Map<ScopedKey, Dependency> collected
    ) {
        Set<ResolvedDependency> firstLevel;
        try {
            firstLevel = configuration.getResolvedConfiguration()
                                      .getFirstLevelModuleDependencies();
        } catch (ResolveException e) {
            throw new DependencyResolutionException(
                    "Could not resolve Gradle configuration '" + configuration.getName() + "': " + e.getMessage(), e);
        }

        Set<ScopedKey> visited = new HashSet<>();
        for (ResolvedDependency direct : firstLevel) {
            addOrUpgrade(collected, toDependency(direct, scope, true, Collections.emptyList()));
            walkChildren(direct, scope, Collections.singletonList(root), collected, visited);
        }
    }

    private void walkChildren(
            ResolvedDependency parent, DependencyScope scope, List<DependencyCoordinates> pathToParent,
            Map<ScopedKey, Dependency> collected, Set<ScopedKey> visited
    ) {
        DependencyCoordinates       parentCoordinates = coordinatesOf(parent);
        List<DependencyCoordinates> pathToChildren    = new ArrayList<>(pathToParent);
        pathToChildren.add(parentCoordinates);

        for (ResolvedDependency child : parent.getChildren()) {
            DependencyCoordinates childCoordinates = coordinatesOf(child);
            ScopedKey             key              = new ScopedKey(childCoordinates.toGav(), scope);

            addOrUpgrade(collected, toDependency(child, scope, false, pathToChildren));

            // Only expand a given module's children once per scope: resolved graphs are DAGs
            // (a module can be reached via multiple paths), and re-walking every diamond shared
            // by many dependents would blow up on large graphs (requirements.md §13, 2,000+ deps).
            if (visited.add(key)) {
                walkChildren(child, scope, pathToChildren, collected, visited);
            }
        }
    }

    private void addOrUpgrade(Map<ScopedKey, Dependency> collected, Dependency candidate) {
        ScopedKey  key      = new ScopedKey(candidate.getCoordinates()
                                                     .toGav(), candidate.getScope());
        Dependency existing = collected.get(key);
        if (existing == null || (!existing.isDirect() && candidate.isDirect())) {
            collected.put(key, candidate);
        }
    }

    private Dependency toDependency(ResolvedDependency resolved, DependencyScope scope, boolean direct, List<DependencyCoordinates> path) {
        return Dependency.builder(coordinatesOf(resolved), scope)
                         .direct(direct)
                         .path(path)
                         .build();
    }

    private DependencyCoordinates coordinatesOf(ResolvedDependency resolved) {
        return new DependencyCoordinates(resolved.getModuleGroup(), resolved.getModuleName(), resolved.getModuleVersion());
    }

    private DependencyCoordinates projectCoordinates() {
        Object group   = project.getGroup();
        Object version = project.getVersion();
        return new DependencyCoordinates(
                group == null ? "" : group.toString(),
                project.getName(),
                version == null ? "" : version.toString()
        );
    }

    /**
     * Dedup key for the collected-dependencies map: a module can legitimately
     * appear once per scope (e.g. resolved for both {@code COMPILE} and
     * {@code TEST}), but within one scope it should only be represented once
     * even if reached via more than one configuration or more than one path.
     */
    private static final class ScopedKey {

        private final String          gav;
        private final DependencyScope scope;

        private ScopedKey(String gav, DependencyScope scope) {
            this.gav = gav;
            this.scope = scope;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ScopedKey)) {
                return false;
            }
            ScopedKey that = (ScopedKey) o;
            return gav.equals(that.gav) && scope == that.scope;
        }

        @Override
        public int hashCode() {
            return Objects.hash(gav, scope);
        }
    }
}
