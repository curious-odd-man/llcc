package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Everything a {@link LicenseDiscoverySource} might need for one dependency,
 * already extracted into build-tool-agnostic form (steps.md Phase 8).
 *
 * <p>Populating this from a <em>real</em> resolved dependency — reading its
 * own POM's {@code <licenses>} block, its Gradle module metadata license
 * field, and locating its resolved jar file — requires build-tool-specific
 * APIs (Maven's model reader / Gradle's artifact metadata), which is Phase
 * 11 (Plugin Integration) glue code, not this package's concern. This
 * package implements the discovery algorithm itself against whatever
 * context it's given; {@link JarManifestDiscoverySource} and
 * {@link LicenseFileDiscoverySource} do genuinely read {@link #getArtifactFile()}
 * for real (pure {@code java.util.jar}, no Gradle/Maven dependency needed
 * for that part).
 */
public final class LicenseDiscoveryContext {

    private final Dependency          dependency;
    private final List<String>        pomLicenseNames;
    private final List<String>        gradleMetadataLicenseNames;
    private final Map<String, String> manifestAttributes;
    private final Path                artifactFile;

    private LicenseDiscoveryContext(Builder builder) {
        this.dependency = Objects.requireNonNull(builder.dependency, "dependency must not be null");
        this.pomLicenseNames = List.copyOf(builder.pomLicenseNames);
        this.gradleMetadataLicenseNames = List.copyOf(builder.gradleMetadataLicenseNames);
        this.manifestAttributes = Collections.unmodifiableMap(new LinkedHashMap<>(builder.manifestAttributes));
        this.artifactFile = builder.artifactFile;
    }

    public Dependency getDependency() {
        return dependency;
    }

    /**
     * Raw {@code <license><name>} text values from this dependency's own
     * POM, in declaration order. May contain more than one entry for a
     * dual/multi-licensed dependency.
     */
    public List<String> getPomLicenseNames() {
        return pomLicenseNames;
    }

    /**
     * Raw license text value(s) from this dependency's Gradle module
     * metadata, in declaration order.
     */
    public List<String> getGradleMetadataLicenseNames() {
        return gradleMetadataLicenseNames;
    }

    /**
     * Raw {@code META-INF/MANIFEST.MF} attributes for this dependency's
     * resolved jar, keyed by header name (e.g. {@code Bundle-License}).
     */
    public Map<String, String> getManifestAttributes() {
        return manifestAttributes;
    }

    /**
     * Path to the resolved jar file, if available, for
     * {@link LicenseFileDiscoverySource} to scan for a bundled
     * {@code LICENSE}/{@code COPYING} file.
     */
    public Optional<Path> getArtifactFile() {
        return Optional.ofNullable(artifactFile);
    }

    public static Builder builder(Dependency dependency) {
        return new Builder(dependency);
    }

    public static final class Builder {

        private final Dependency          dependency;
        private       List<String>        pomLicenseNames            = Collections.emptyList();
        private       List<String>        gradleMetadataLicenseNames = Collections.emptyList();
        private       Map<String, String> manifestAttributes         = Collections.emptyMap();
        private       Path                artifactFile;

        private Builder(Dependency dependency) {
            this.dependency = dependency;
        }

        public Builder pomLicenseNames(List<String> pomLicenseNames) {
            this.pomLicenseNames = Objects.requireNonNull(pomLicenseNames, "pomLicenseNames must not be null");
            return this;
        }

        public Builder gradleMetadataLicenseNames(List<String> gradleMetadataLicenseNames) {
            this.gradleMetadataLicenseNames = Objects.requireNonNull(gradleMetadataLicenseNames, "gradleMetadataLicenseNames must not be null");
            return this;
        }

        public Builder manifestAttributes(Map<String, String> manifestAttributes) {
            this.manifestAttributes = Objects.requireNonNull(manifestAttributes, "manifestAttributes must not be null");
            return this;
        }

        public Builder artifactFile(Path artifactFile) {
            this.artifactFile = artifactFile;
            return this;
        }

        public LicenseDiscoveryContext build() {
            return new LicenseDiscoveryContext(this);
        }
    }
}
