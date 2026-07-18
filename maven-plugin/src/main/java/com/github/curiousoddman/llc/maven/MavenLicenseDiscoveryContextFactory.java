package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.discovery.JarManifestReader;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llc.core.discovery.PomLicenseParser;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.project.MavenProject;

import java.nio.file.Path;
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
 */
public final class MavenLicenseDiscoveryContextFactory implements Function<Dependency, LicenseDiscoveryContext> {

    private final MavenProject mavenProject;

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
        String gav = dependency.getCoordinates().toGav();
        Set<Artifact> artifacts = mavenProject.getArtifacts();
        if (artifacts == null) {
            return Optional.empty();
        }
        for (Artifact artifact : artifacts) {
            String candidateGav = artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getVersion();
            if (candidateGav.equals(gav)) {
                return Optional.of(artifact);
            }
        }
        return Optional.empty();
    }

    private static Path siblingPomFile(Path jarFile) {
        String fileName = jarFile.getFileName().toString();
        int lastDot = fileName.lastIndexOf('.');
        String baseName = lastDot >= 0 ? fileName.substring(0, lastDot) : fileName;
        return jarFile.resolveSibling(baseName + ".pom");
    }
}
