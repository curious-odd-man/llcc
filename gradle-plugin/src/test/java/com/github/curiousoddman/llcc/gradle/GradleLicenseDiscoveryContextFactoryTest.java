package com.github.curiousoddman.llcc.gradle;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit-level only: a {@link ProjectBuilder} project has no resolvable configurations wired to a
 * real repository, so these tests confirm the factory degrades gracefully (empty context) rather
 * than exercising real POM/manifest resolution — that's what
 * {@link CheckLicensesTaskFunctionalTest} (steps.md Phase 13) exercises, against the shared
 * fixture roster via a real Gradle TestKit build.
 */
class GradleLicenseDiscoveryContextFactoryTest {

    @Test
    void constructorRejectsNullProject() {
        assertThatThrownBy(() -> new GradleLicenseDiscoveryContextFactory(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void applyRejectsNullDependency() {
        Project                              project = ProjectBuilder.builder()
                                                                     .build();
        GradleLicenseDiscoveryContextFactory factory = new GradleLicenseDiscoveryContextFactory(project);

        assertThatThrownBy(() -> factory.apply(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void returnsEmptyContextWhenDependencyIsNotInAnyResolvableConfiguration() {
        Project                              project = ProjectBuilder.builder()
                                                                     .build();
        GradleLicenseDiscoveryContextFactory factory = new GradleLicenseDiscoveryContextFactory(project);
        Dependency dependency = Dependency.builder(
                                                  new DependencyCoordinates("org.unknown", "not-a-dependency", "1.0.0"), DependencyScope.COMPILE
                                          )
                                          .build();

        LicenseDiscoveryContext context = factory.apply(dependency);

        assertThat(context.getDependency()).isEqualTo(dependency);
        assertThat(context.getPomLicenseNames()).isEmpty();
        assertThat(context.getManifestAttributes()).isEmpty();
        assertThat(context.getArtifactFile()).isEmpty();
    }

    @Test
    void repeatedApplyCallsForDifferentDependenciesAllDegradeGracefully() {
        // Exercises the lazily-built, cached indexes (steps.md Phase 14 performance) across
        // multiple calls on the same factory instance, not just a single one-shot lookup.
        Project                              project = ProjectBuilder.builder()
                                                                     .build();
        GradleLicenseDiscoveryContextFactory factory = new GradleLicenseDiscoveryContextFactory(project);

        for (int i = 0; i < 3; i++) {
            Dependency dependency = Dependency.builder(
                                                      new DependencyCoordinates("org.unknown", "not-a-dependency-" + i, "1.0.0"), DependencyScope.COMPILE
                                              )
                                              .build();

            LicenseDiscoveryContext context = factory.apply(dependency);

            assertThat(context.getDependency()).isEqualTo(dependency);
            assertThat(context.getArtifactFile()).isEmpty();
        }
    }
}
