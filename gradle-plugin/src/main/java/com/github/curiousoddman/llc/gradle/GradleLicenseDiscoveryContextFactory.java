package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.discovery.JarManifestReader;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llc.core.discovery.PomLicenseParser;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.ModuleVersionIdentifier;
import org.gradle.api.artifacts.ResolveException;
import org.gradle.api.artifacts.ResolvedArtifact;
import org.gradle.api.artifacts.component.ComponentIdentifier;
import org.gradle.api.artifacts.result.ArtifactResolutionResult;
import org.gradle.api.artifacts.result.ArtifactResult;
import org.gradle.api.artifacts.result.ComponentArtifactsResult;
import org.gradle.api.artifacts.result.ResolvedArtifactResult;
import org.gradle.api.artifacts.result.ResolvedComponentResult;
import org.gradle.maven.MavenModule;
import org.gradle.maven.MavenPomArtifact;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Builds a real {@link LicenseDiscoveryContext} for one already-resolved Gradle {@link Dependency}
 * (requirements.md Section 6.2; steps.md Phase 11), the piece {@link GradleDependencyResolver}
 * deliberately leaves to a later phase: locating the dependency's resolved jar (for manifest and
 * bundled-license-file scanning) and its POM (for {@code <licenses>} text).
 *
 * <p>Gradle module metadata license text ({@link LicenseDiscoveryContext#getGradleMetadataLicenseNames()})
 * is left empty by this adapter: unlike a dependency's POM, its Gradle Module Metadata ({@code .module})
 * license field has no equivalently simple, officially supported single-artifact resolution query
 * the way {@code MavenPomArtifact} does for POMs — parsing it would mean hand-rolling a resolver
 * against Gradle's internal metadata cache format, which is out of proportion to how rarely a
 * dependency's <em>only</em> license signal is Gradle metadata rather than its POM, manifest, or
 * bundled license file. {@link com.github.curiousoddman.llc.core.discovery.GradleMetadataDiscoverySource}
 * and {@link com.github.curiousoddman.llc.core.discovery.SpdxMetadataDiscoverySource}'s Gradle-metadata
 * branch therefore never contribute a candidate for this adapter in v1.
 *
 * <p>Both the jar file lookup and the POM lookup are best-effort: a resolution hiccup on either
 * (a project dependency with no jar, a component Gradle's {@code ArtifactResolutionQuery} can't
 * resolve a POM for) simply leaves the corresponding context field empty, letting discovery fall
 * through to whatever lower-priority sources can still find something, rather than failing the
 * whole build over one dependency's metadata being awkward to fetch.
 */
public final class GradleLicenseDiscoveryContextFactory implements Function<Dependency, LicenseDiscoveryContext> {

    private static final List<String> CANDIDATE_CONFIGURATIONS = List.of(
            "compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath");

    private final Project project;

    public GradleLicenseDiscoveryContextFactory(Project project) {
        this.project = Objects.requireNonNull(project, "project must not be null");
    }

    @Override
    public LicenseDiscoveryContext apply(Dependency dependency) {
        Objects.requireNonNull(dependency, "dependency must not be null");

        Optional<File> artifactFile = findArtifactFile(dependency);
        Map<String, String> manifestAttributes = artifactFile
                .map(file -> JarManifestReader.readMainAttributes(file.toPath()))
                .orElse(Map.of());
        List<String> pomLicenseNames = findComponentIdentifier(dependency)
                .map(this::resolvePomLicenseNames)
                .orElse(List.of());

        LicenseDiscoveryContext.Builder builder = LicenseDiscoveryContext.builder(dependency)
                .manifestAttributes(manifestAttributes)
                .pomLicenseNames(pomLicenseNames);
        artifactFile.ifPresent(file -> builder.artifactFile(file.toPath()));
        return builder.build();
    }

    private Optional<File> findArtifactFile(Dependency dependency) {
        String gav = dependency.getCoordinates().toGav();
        for (String configurationName : CANDIDATE_CONFIGURATIONS) {
            Configuration configuration = project.getConfigurations().findByName(configurationName);
            if (configuration == null || !configuration.isCanBeResolved()) {
                continue;
            }
            try {
                for (ResolvedArtifact artifact : configuration.getResolvedConfiguration().getResolvedArtifacts()) {
                    if (gav.equals(gavOf(artifact.getModuleVersion().getId()))) {
                        return Optional.of(artifact.getFile());
                    }
                }
            } catch (ResolveException e) {
                // Already resolved successfully during dependency resolution; a failure here would
                // be surprising, but isn't this adapter's problem to report a second time.
            }
        }
        return Optional.empty();
    }

    private Optional<ComponentIdentifier> findComponentIdentifier(Dependency dependency) {
        String gav = dependency.getCoordinates().toGav();
        for (String configurationName : CANDIDATE_CONFIGURATIONS) {
            Configuration configuration = project.getConfigurations().findByName(configurationName);
            if (configuration == null || !configuration.isCanBeResolved()) {
                continue;
            }
            try {
                for (ResolvedComponentResult component :
                        configuration.getIncoming().getResolutionResult().getAllComponents()) {
                    ModuleVersionIdentifier moduleVersion = component.getModuleVersion();
                    if (moduleVersion != null && gav.equals(gavOf(moduleVersion))) {
                        return Optional.of(component.getId());
                    }
                }
            } catch (ResolveException e) {
                // Same reasoning as findArtifactFile: best-effort only.
            }
        }
        return Optional.empty();
    }

    private List<String> resolvePomLicenseNames(ComponentIdentifier componentId) {
        try {
            ArtifactResolutionResult result = project.getDependencies()
                    .createArtifactResolutionQuery()
                    .forComponents(componentId)
                    .withArtifacts(MavenModule.class, MavenPomArtifact.class)
                    .execute();
            for (ComponentArtifactsResult component : result.getResolvedComponents()) {
                for (ArtifactResult artifactResult : component.getArtifacts(MavenPomArtifact.class)) {
                    if (artifactResult instanceof ResolvedArtifactResult) {
                        File pomFile = ((ResolvedArtifactResult) artifactResult).getFile();
                        return PomLicenseParser.parseLicenseNames(pomFile.toPath());
                    }
                }
            }
        } catch (RuntimeException e) {
            // Best-effort: falls through to manifest/license-file discovery sources instead.
        }
        return List.of();
    }

    private static String gavOf(ModuleVersionIdentifier id) {
        return id.getGroup() + ":" + id.getName() + ":" + id.getVersion();
    }
}
