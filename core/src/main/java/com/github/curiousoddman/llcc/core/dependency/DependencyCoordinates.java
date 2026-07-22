package com.github.curiousoddman.llcc.core.dependency;

import java.util.Objects;

/**
 * Group/artifact/version coordinates identifying a dependency, independent
 * of whether it came from Gradle or Maven.
 *
 * <p>Used both as the identity of a {@link Dependency} and as the key shape
 * for policy {@code overrides} (requirements.md Section 6.6, e.g.
 * {@code org.foo:legacy-lib}).
 */
public final class DependencyCoordinates {

    private final String groupId;
    private final String artifactId;
    private final String version;

    public DependencyCoordinates(String groupId, String artifactId, String version) {
        this.groupId = Objects.requireNonNull(groupId, "groupId must not be null");
        this.artifactId = Objects.requireNonNull(artifactId, "artifactId must not be null");
        this.version = Objects.requireNonNull(version, "version must not be null");
    }

    public String getGroupId() {
        return groupId;
    }

    public String getArtifactId() {
        return artifactId;
    }

    public String getVersion() {
        return version;
    }

    /**
     * {@code group:artifact} form, used as the key shape for
     * {@code overrides:} entries (requirements.md Section 6.6).
     */
    public String toGa() {
        return groupId + ":" + artifactId;
    }

    /**
     * {@code group:artifact:version} form, used in report output
     * (requirements.md Section 7, Section 9).
     */
    public String toGav() {
        return groupId + ":" + artifactId + ":" + version;
    }

    @Override
    public String toString() {
        return toGav();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DependencyCoordinates)) {
            return false;
        }
        DependencyCoordinates that = (DependencyCoordinates) o;
        return groupId.equals(that.groupId)
                && artifactId.equals(that.artifactId)
                && version.equals(that.version);
    }

    @Override
    public int hashCode() {
        return Objects.hash(groupId, artifactId, version);
    }
}
