package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llc.core.dependency.DependencyScope;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryContext;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit-level only: exercises graceful degradation when a dependency isn't found among the
 * project's resolved artifacts. Real POM/manifest resolution against fixture jars is exercised by
 * {@link CheckLicensesMojoFixtureIntegrationTest} (steps.md Phase 13) instead.
 */
class MavenLicenseDiscoveryContextFactoryTest {

    @Test
    void constructorRejectsNullProject() {
        assertThatThrownBy(() -> new MavenLicenseDiscoveryContextFactory(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void applyRejectsNullDependency() {
        MavenProject project = new MavenProject();
        project.setArtifacts(Collections.emptySet());
        MavenLicenseDiscoveryContextFactory factory = new MavenLicenseDiscoveryContextFactory(project);

        assertThatThrownBy(() -> factory.apply(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void returnsEmptyContextWhenDependencyHasNoMatchingArtifact() {
        MavenProject project = new MavenProject();
        project.setArtifacts(Collections.emptySet());
        MavenLicenseDiscoveryContextFactory factory = new MavenLicenseDiscoveryContextFactory(project);

        Dependency dependency = Dependency.builder(
                new DependencyCoordinates("org.unknown", "not-a-dependency", "1.0.0"), DependencyScope.COMPILE
        ).build();

        LicenseDiscoveryContext context = factory.apply(dependency);

        assertThat(context.getDependency()).isEqualTo(dependency);
        assertThat(context.getPomLicenseNames()).isEmpty();
        assertThat(context.getManifestAttributes()).isEmpty();
        assertThat(context.getArtifactFile()).isEmpty();
    }

    @Test
    void returnsEmptyContextWhenProjectArtifactsIsNull() {
        MavenProject project = new MavenProject();
        project.setArtifacts(null);
        MavenLicenseDiscoveryContextFactory factory = new MavenLicenseDiscoveryContextFactory(project);

        Dependency dependency = Dependency.builder(
                new DependencyCoordinates("org.unknown", "not-a-dependency", "1.0.0"), DependencyScope.COMPILE
        ).build();

        LicenseDiscoveryContext context = factory.apply(dependency);

        assertThat(context.getPomLicenseNames()).isEmpty();
        assertThat(context.getArtifactFile()).isEmpty();
    }
}
