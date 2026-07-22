package com.github.curiousoddman.llcc.core.fixtures;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Lays out fixture dependencies as a real local Maven-repository-layout directory (steps.md
 * Phase 12 "Fake repository"): {@code <root>/<group/as/path>/<artifactId>/<version>/
 * <artifactId>-<version>.{jar,pom}}, the same layout Maven Central and {@code ~/.m2/repository}
 * use.
 *
 * <p>This exists specifically for Gradle TestKit fixture projects (steps.md Phase 13), which run
 * a <em>real</em> Gradle build in a subprocess and therefore need dependencies to be genuinely
 * resolvable from a {@code maven { url = ... } } repository declaration — unlike Maven's own
 * integration tests, which can hand {@code MavenProject}/{@code Artifact} fixture jars directly to
 * discovery-context-building code without a real repository at all.
 */
public final class FixtureRepositoryBuilder {

    private FixtureRepositoryBuilder() {
    }

    /**
     * Materializes every fixture in {@link FixtureDependencies#ALL} under {@code repositoryRoot}.
     */
    public static Path build(Path repositoryRoot) throws IOException {
        return build(repositoryRoot, FixtureDependencies.ALL);
    }

    public static Path build(Path repositoryRoot, List<FixtureDependency> fixtures) throws IOException {
        Objects.requireNonNull(repositoryRoot, "repositoryRoot must not be null");
        Objects.requireNonNull(fixtures, "fixtures must not be null");

        for (FixtureDependency fixture : fixtures) {
            Path artifactDirectory = artifactDirectory(repositoryRoot, fixture.getCoordinates());
            Files.createDirectories(artifactDirectory);

            String baseName = fixture.getCoordinates()
                                     .getArtifactId() + "-" + fixture.getCoordinates()
                                                                     .getVersion();
            FixtureJarWriter.write(fixture, artifactDirectory.resolve(baseName + ".jar"));
            FixturePomWriter.write(fixture, artifactDirectory.resolve(baseName + ".pom"));
        }
        return repositoryRoot;
    }

    private static Path artifactDirectory(Path repositoryRoot, DependencyCoordinates coordinates) {
        Path groupPath = repositoryRoot;
        for (String segment : coordinates.getGroupId()
                                         .split("\\.")) {
            groupPath = groupPath.resolve(segment);
        }
        return groupPath.resolve(coordinates.getArtifactId())
                        .resolve(coordinates.getVersion());
    }
}
