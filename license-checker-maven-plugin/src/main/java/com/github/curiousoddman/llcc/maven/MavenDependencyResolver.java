package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolutionRequest;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.project.MavenProject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Maven adapter for {@link DependencyResolver} (requirements.md §6.1,
 * §6.8; steps.md Phase 7).
 *
 * <p>Reads {@link MavenProject#getArtifacts()} — the flat, already-resolved
 * artifact set (direct + transitive, post conflict-resolution) that Maven's
 * own dependency-resolution lifecycle populates — and maps each
 * {@link Artifact} onto {@link Dependency}.
 *
 * <p><b>Precondition:</b> the Mojo that constructs this resolver must
 * declare a {@code requiresDependencyResolution} scope wide enough to cover
 * whatever scopes will be requested (e.g. {@code ResolutionScope.TEST} to
 * cover everything); wiring that annotation onto {@code CheckLicensesMojo}
 * is a Phase 11 task. Note that this can't be enforced defensively here:
 * {@link MavenProject#getArtifacts()} returns an empty {@code Set} rather
 * than {@code null} when resolution hasn't run, which is indistinguishable
 * from a project that genuinely has zero dependencies — a missing/too-narrow
 * {@code requiresDependencyResolution} would silently under-resolve rather
 * than throw. A genuine repository/version resolution failure, on the other
 * hand, would already have failed the Maven reactor before this adapter
 * ever runs, so this class has no resolution-failure case of its own to
 * guard against.
 *
 * <h2>Scope mapping</h2>
 * Unlike the Gradle adapter, Maven has first-class support for both
 * {@code provided} and {@code optional}: every {@link Artifact} carries its
 * own {@link Artifact#getScope()}, and {@link Artifact#isOptional()} is a
 * genuine per-dependency flag — Maven's convention is that an optional
 * dependency isn't inherited by consumers regardless of its underlying
 * scope. To preserve that distinction under this project's single
 * {@link DependencyScope} enum, an optional artifact is always classified
 * as {@link DependencyScope#OPTIONAL}, taking priority over its raw Maven
 * scope:
 * <table>
 *   <caption>Scope to DependencyScope mapping</caption>
 *   <tr><th>Maven artifact state</th><th>{@link DependencyScope}</th></tr>
 *   <tr><td>{@code optional == true} (any scope)</td><td>{@code OPTIONAL}</td></tr>
 *   <tr><td>{@code compile}</td><td>{@code COMPILE}</td></tr>
 *   <tr><td>{@code runtime}</td><td>{@code RUNTIME}</td></tr>
 *   <tr><td>{@code test}</td><td>{@code TEST}</td></tr>
 *   <tr><td>{@code provided}</td><td>{@code PROVIDED}</td></tr>
 *   <tr><td>{@code system}</td><td>unsupported — skipped (local file-path
 *   dependencies aren't resolved from a repository, so licensing them the
 *   same way doesn't apply)</td></tr>
 * </table>
 *
 * <p>A dependency's {@link Dependency#getExclusions()} is left empty for
 * this adapter, for the same reason as the Gradle adapter: Maven's
 * {@code <exclusions>} only carry group/artifact (no version), which
 * doesn't fit the full-GAV {@link DependencyCoordinates} shape
 * {@link Dependency#getExclusions()} expects.
 */
public final class MavenDependencyResolver implements DependencyResolver {

    private final MavenProject mavenProject;

    public MavenDependencyResolver(MavenProject mavenProject) {
        this.mavenProject = Objects.requireNonNull(mavenProject, "mavenProject must not be null");
    }

    @Override
    public List<Dependency> resolveDependencies(DependencyResolutionRequest request) {
        Objects.requireNonNull(request, "request must not be null");

        Set<Artifact> artifacts = mavenProject.getArtifacts();
        if (artifacts == null) {
            // Defensive only: in practice MavenProject#getArtifacts() defaults to an
            // empty Set rather than null, but a hand-built MavenProject in a test or
            // some future Maven version might not guarantee that.
            return Collections.emptyList();
        }

        List<Dependency> result = new ArrayList<>();
        for (Artifact artifact : artifacts) {
            DependencyScope scope = toDependencyScope(artifact);
            if (scope == null || !request.includes(scope)) {
                continue;
            }
            result.add(toDependency(artifact, scope));
        }
        return result;
    }

    private DependencyScope toDependencyScope(Artifact artifact) {
        if (artifact.isOptional()) {
            return DependencyScope.OPTIONAL;
        }
        String mavenScope = artifact.getScope();
        if (mavenScope == null) {
            return DependencyScope.COMPILE;
        }
        switch (mavenScope.toLowerCase(Locale.ROOT)) {
            case Artifact.SCOPE_COMPILE:
                return DependencyScope.COMPILE;
            case Artifact.SCOPE_RUNTIME:
                return DependencyScope.RUNTIME;
            case Artifact.SCOPE_TEST:
                return DependencyScope.TEST;
            case Artifact.SCOPE_PROVIDED:
                return DependencyScope.PROVIDED;
            case Artifact.SCOPE_SYSTEM:
            default:
                return null;
        }
    }

    private Dependency toDependency(Artifact artifact, DependencyScope scope) {
        DependencyCoordinates coordinates = new DependencyCoordinates(
                artifact.getGroupId(), artifact.getArtifactId(), artifact.getVersion());

        List<String> trail = artifact.getDependencyTrail();
        if (trail == null) {
            trail = Collections.emptyList();
        }
        boolean direct = trail.size() <= 2;
        List<DependencyCoordinates> path = direct
                ? Collections.emptyList()
                : parseTrailAncestors(trail.subList(0, trail.size() - 1));

        return Dependency.builder(coordinates, scope)
                         .direct(direct)
                         .path(path)
                         .build();
    }

    /**
     * Parses the leading entries of {@link Artifact#getDependencyTrail()}
     * (everything except the artifact's own trailing entry) into
     * {@link DependencyCoordinates}. Each trail entry's exact middle
     * segments vary (packaging/type, optionally a classifier), but
     * groupId is always first and version is always last, so only those
     * two positions are relied on. Entries that don't even have that much
     * structure are skipped rather than failing the whole resolution — the
     * path is best-effort, informational ancestry for reports, not
     * something evaluation correctness depends on.
     */
    private List<DependencyCoordinates> parseTrailAncestors(List<String> trailPrefix) {
        List<DependencyCoordinates> path = new ArrayList<>(trailPrefix.size());
        for (String entry : trailPrefix) {
            String[] parts = entry.split(":");
            if (parts.length < 3) {
                continue;
            }
            path.add(new DependencyCoordinates(parts[0], parts[1], parts[parts.length - 1]));
        }
        return path;
    }
}
