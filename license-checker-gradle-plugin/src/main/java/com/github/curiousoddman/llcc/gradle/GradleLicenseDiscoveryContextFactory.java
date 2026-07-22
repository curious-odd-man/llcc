package com.github.curiousoddman.llcc.gradle;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.discovery.JarManifestReader;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.discovery.PomLicenseParser;
import com.github.curiousoddman.llcc.core.discovery.GradleMetadataDiscoverySource;
import com.github.curiousoddman.llcc.core.discovery.SpdxMetadataDiscoverySource;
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
import java.util.HashMap;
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
 * bundled license file. {@link GradleMetadataDiscoverySource}
 * and {@link SpdxMetadataDiscoverySource}'s Gradle-metadata
 * branch therefore never contribute a candidate for this adapter in v1.
 *
 * <p>Both the jar file lookup and the POM lookup are best-effort: a resolution hiccup on either
 * (a project dependency with no jar, a component Gradle's {@code ArtifactResolutionQuery} can't
 * resolve a POM for) simply leaves the corresponding context field empty, letting discovery fall
 * through to whatever lower-priority sources can still find something, rather than failing the
 * whole build over one dependency's metadata being awkward to fetch.
 *
 * <h2>Performance (requirements.md Section 13, "2,000+ dependencies" / "Cache license lookups")</h2>
 * A single instance of this class is created per {@code checkLicenses} execution and reused for
 * every {@link Dependency} in the graph, so each candidate configuration's resolved artifact/
 * component set is only walked <em>once</em> per run — indexed into {@link #artifactFilesByGav}
 * and {@link #componentIdsByGav} on first use — rather than re-scanned from scratch for every
 * single dependency (which would make the whole discovery phase quadratic in the number of
 * dependencies). {@link #resolvePomLicenseNames}, the one operation here that can trigger real
 * artifact resolution work, is additionally memoized per GAV in {@link #pomLicenseNamesByGav}, so
 * a module appearing in more than one configuration (e.g. both {@code compileClasspath} and
 * {@code runtimeClasspath}) only has its POM resolved and parsed once.
 */
public final class GradleLicenseDiscoveryContextFactory implements Function<Dependency, LicenseDiscoveryContext> {

    private static final List<String> CANDIDATE_CONFIGURATIONS = List.of(
            "compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath");

    private final Project project;

    // Lazily built on first use, then reused for the rest of this factory's lifetime (see class
    // javadoc "Performance" section) — null until first needed, since building them touches
    // Gradle's resolution machinery and shouldn't happen for a project with nothing to check.
    private       Map<String, File>                artifactFilesByGav;
    private       Map<String, ComponentIdentifier> componentIdsByGav;
    private final Map<String, List<String>>        pomLicenseNamesByGav = new HashMap<>();

    public GradleLicenseDiscoveryContextFactory(Project project) {
        this.project = Objects.requireNonNull(project, "project must not be null");
    }

    @Override
    public LicenseDiscoveryContext apply(Dependency dependency) {
        Objects.requireNonNull(dependency, "dependency must not be null");
        String gav = dependency.getCoordinates()
                               .toGav();

        Optional<File> artifactFile = Optional.ofNullable(artifactFilesByGav().get(gav));
        Map<String, String> manifestAttributes = artifactFile
                .map(file -> JarManifestReader.readMainAttributes(file.toPath()))
                .orElse(Map.of());
        List<String> pomLicenseNames = pomLicenseNamesByGav.computeIfAbsent(gav, key -> {
            ComponentIdentifier componentId = componentIdsByGav().get(key);
            return componentId == null ? List.of() : resolvePomLicenseNames(componentId);
        });

        LicenseDiscoveryContext.Builder builder = LicenseDiscoveryContext.builder(dependency)
                                                                         .manifestAttributes(manifestAttributes)
                                                                         .pomLicenseNames(pomLicenseNames);
        artifactFile.ifPresent(file -> builder.artifactFile(file.toPath()));
        return builder.build();
    }

    private Map<String, File> artifactFilesByGav() {
        if (artifactFilesByGav == null) {
            artifactFilesByGav = buildArtifactFileIndex();
        }
        return artifactFilesByGav;
    }

    private Map<String, ComponentIdentifier> componentIdsByGav() {
        if (componentIdsByGav == null) {
            componentIdsByGav = buildComponentIdentifierIndex();
        }
        return componentIdsByGav;
    }

    private Map<String, File> buildArtifactFileIndex() {
        Map<String, File> index = new HashMap<>();
        for (String configurationName : CANDIDATE_CONFIGURATIONS) {
            Configuration configuration = project.getConfigurations()
                                                 .findByName(configurationName);
            if (configuration == null || !configuration.isCanBeResolved()) {
                continue;
            }
            try {
                for (ResolvedArtifact artifact : configuration.getResolvedConfiguration()
                                                              .getResolvedArtifacts()) {
                    index.putIfAbsent(gavOf(artifact.getModuleVersion()
                                                    .getId()), artifact.getFile());
                }
            } catch (ResolveException e) {
                // Already resolved successfully during dependency resolution; a failure here would
                // be surprising, but isn't this adapter's problem to report a second time.
            }
        }
        return index;
    }

    private Map<String, ComponentIdentifier> buildComponentIdentifierIndex() {
        Map<String, ComponentIdentifier> index = new HashMap<>();
        for (String configurationName : CANDIDATE_CONFIGURATIONS) {
            Configuration configuration = project.getConfigurations()
                                                 .findByName(configurationName);
            if (configuration == null || !configuration.isCanBeResolved()) {
                continue;
            }
            try {
                for (ResolvedComponentResult component :
                        configuration.getIncoming()
                                     .getResolutionResult()
                                     .getAllComponents()) {
                    ModuleVersionIdentifier moduleVersion = component.getModuleVersion();
                    if (moduleVersion != null) {
                        index.putIfAbsent(gavOf(moduleVersion), component.getId());
                    }
                }
            } catch (ResolveException e) {
                // Same reasoning as buildArtifactFileIndex: best-effort only.
            }
        }
        return index;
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
