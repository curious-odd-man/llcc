package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.discovery.JarManifestReader;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.discovery.PomLicenseParser;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.project.MavenProject;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Builds a real {@link LicenseDiscoveryContext} for one already-resolved Maven {@link Dependency}
 * (requirements.md Section 6.2; steps.md Phase 11), the piece {@link MavenDependencyResolver}
 * deliberately leaves to a later phase: locating the dependency's resolved jar (for manifest and
 * bundled-license-file scanning) and its POM (for {@code <licenses>} text).
 *
 * <p>Rather than pulling in a {@code ProjectBuilder} component to build each dependency's own
 * {@link MavenProject} model just to read its {@code <licenses>} block, this relies on the local
 * Maven repository's well-defined layout: a resolved artifact's POM always sits alongside its jar,
 * differing only in file extension (e.g. {@code foo-1.0.jar} / {@code foo-1.0.pom}) — the same
 * convention Maven itself depends on. This is best-effort like the Gradle adapter's POM lookup:
 * if the sibling {@code .pom} file isn't there (e.g. it was pruned from a minimal local repo
 * mirror), {@link PomLicenseParser#parseLicenseNames(Path)} simply returns no candidates and
 * discovery falls through to manifest/license-file scanning instead.
 *
 * <h2>Performance (requirements.md Section 13, "2,000+ dependencies")</h2>
 * A single instance of this class is created per {@code check} execution and reused for every
 * {@link Dependency} in the graph. {@link #artifactsByGav} indexes {@link MavenProject#getArtifacts()}
 * by GAV exactly once, on first use, so looking up a dependency's {@link Artifact} is O(1)
 * amortized instead of a fresh linear scan of the whole artifact set per dependency (which would
 * make discovery quadratic in the size of the dependency graph).
 */
public final class MavenLicenseDiscoveryContextFactory implements Function<Dependency, LicenseDiscoveryContext> {

    private final MavenProject mavenProject;

    // Lazily built on first use, then reused for the rest of this factory's lifetime.
    private Map<String, Artifact> artifactsByGav;

    public MavenLicenseDiscoveryContextFactory(MavenProject mavenProject) {
        this.mavenProject = Objects.requireNonNull(mavenProject, "mavenProject must not be null");
    }

    @Override
    public LicenseDiscoveryContext apply(Dependency dependency) {
        Objects.requireNonNull(dependency, "dependency must not be null");

        Optional<Path> artifactFile = findArtifact(dependency)
                .map(Artifact::getFile)
                .filter(Objects::nonNull)
                .map(java.io.File::toPath);

        Map<String, String> manifestAttributes = artifactFile
                .map(JarManifestReader::readMainAttributes)
                .orElse(Map.of());
        List<String> pomLicenseNames = artifactFile
                .map(MavenLicenseDiscoveryContextFactory::siblingPomFile)
                .map(PomLicenseParser::parseLicenseNames)
                .orElse(List.of());

        LicenseDiscoveryContext.Builder builder = LicenseDiscoveryContext.builder(dependency)
                                                                         .manifestAttributes(manifestAttributes)
                                                                         .pomLicenseNames(pomLicenseNames);
        artifactFile.ifPresent(builder::artifactFile);
        return builder.build();
    }

    private Optional<Artifact> findArtifact(Dependency dependency) {
        return Optional.ofNullable(artifactsByGav().get(dependency.getCoordinates()
                                                                  .toGav()));
    }

    private Map<String, Artifact> artifactsByGav() {
        if (artifactsByGav == null) {
            artifactsByGav = buildArtifactIndex();
        }
        return artifactsByGav;
    }

    private Map<String, Artifact> buildArtifactIndex() {
        Set<Artifact> artifacts = mavenProject.getArtifacts();
        if (artifacts == null) {
            return Map.of();
        }
        Map<String, Artifact> index = new HashMap<>();
        for (Artifact artifact : artifacts) {
            String gav = artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getVersion();
            index.putIfAbsent(gav, artifact);
        }
        return index;
    }

    private static Path siblingPomFile(Path jarFile) {
        String fileName = jarFile.getFileName()
                                 .toString();
        int    lastDot  = fileName.lastIndexOf('.');
        String baseName = lastDot >= 0 ? fileName.substring(0, lastDot) : fileName;
        return jarFile.resolveSibling(baseName + ".pom");
    }
}
