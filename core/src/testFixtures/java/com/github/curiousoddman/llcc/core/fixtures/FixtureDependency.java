package com.github.curiousoddman.llcc.core.fixtures;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One shared fixture "dependency": everything needed to materialize a real fixture jar/POM
 * (steps.md Phase 12 "Fixture jars") plus the expected outcome once it's run through discovery
 * and evaluated against {@link FixturePolicy} — the "golden" answer Phase 13's Gradle TestKit and
 * Maven harness suites, and this module's own {@code FixtureRosterTest}, all assert against.
 *
 * <p>Deliberately plain data, no behavior: {@link FixtureJarWriter}/{@link FixturePomWriter}
 * consume the metadata fields to produce real files; the {@code expected*} fields are read-only
 * assertions, not something discovery/evaluation code ever looks at.
 */
public final class FixtureDependency {

    private final DependencyCoordinates coordinates;
    private final String                description;
    private final List<String>          pomLicenseNames;
    private final Map<String, String>   manifestAttributes;
    private final String                licenseFileText;
    private final String                expectedLicenseIdentifier;
    private final EvaluationStatus      expectedStatus;
    private final boolean               expectedConflicting;

    FixtureDependency(Builder builder) {
        this.coordinates = Objects.requireNonNull(builder.coordinates, "coordinates must not be null");
        this.description = Objects.requireNonNull(builder.description, "description must not be null");
        this.pomLicenseNames = List.copyOf(builder.pomLicenseNames);
        this.manifestAttributes = Map.copyOf(builder.manifestAttributes);
        this.licenseFileText = builder.licenseFileText;
        this.expectedLicenseIdentifier = builder.expectedLicenseIdentifier;
        this.expectedStatus = Objects.requireNonNull(builder.expectedStatus, "expectedStatus must not be null");
        this.expectedConflicting = builder.expectedConflicting;
    }

    public DependencyCoordinates getCoordinates() {
        return coordinates;
    }

    /**
     * Human-readable summary of what this fixture demonstrates, e.g. "Apache-2.0 declared via
     * POM license block only" — surfaced in test failure messages so a broken fixture is
     * self-explanatory without cross-referencing this class.
     */
    public String getDescription() {
        return description;
    }

    /**
     * Raw {@code <license><name>} text to embed in the fixture's generated POM. Empty for
     * fixtures whose license signal comes from elsewhere (manifest, license file, or nowhere).
     */
    public List<String> getPomLicenseNames() {
        return pomLicenseNames;
    }

    /**
     * {@code META-INF/MANIFEST.MF} main attributes to embed in the fixture's generated jar.
     */
    public Map<String, String> getManifestAttributes() {
        return manifestAttributes;
    }

    /**
     * Full text of a bundled {@code LICENSE} file to embed in the fixture's generated jar, for
     * {@code LicenseFileDiscoverySource}'s fingerprint matching. Empty for fixtures with no
     * bundled license file.
     */
    public Optional<String> getLicenseFileText() {
        return Optional.ofNullable(licenseFileText);
    }

    /**
     * The SPDX identifier (or compound expression) discovery + evaluation should resolve for this
     * fixture. Empty for the fixture(s) with no discoverable license at all.
     */
    public Optional<String> getExpectedLicenseIdentifier() {
        return Optional.ofNullable(expectedLicenseIdentifier);
    }

    /**
     * The {@link EvaluationStatus} this fixture should receive when evaluated against
     * {@link FixturePolicy#asPolicy()}.
     */
    public EvaluationStatus getExpectedStatus() {
        return expectedStatus;
    }

    /**
     * Whether discovery should find more than one distinct candidate license for this fixture
     * (requirements.md Section 6.2 conflict reporting) — {@code true} only for the fixture
     * deliberately carrying disagreeing license signals across sources.
     */
    public boolean isExpectedConflicting() {
        return expectedConflicting;
    }

    static Builder builder(String groupId, String artifactId, String version, String description) {
        return new Builder(new DependencyCoordinates(groupId, artifactId, version), description);
    }

    @Override
    public String toString() {
        return coordinates.toGav() + " (" + description + ")";
    }

    static final class Builder {

        private final DependencyCoordinates coordinates;
        private final String                description;
        private       List<String>          pomLicenseNames    = List.of();
        private       Map<String, String>   manifestAttributes = Map.of();
        private       String                licenseFileText;
        private       String                expectedLicenseIdentifier;
        private       EvaluationStatus      expectedStatus;
        private       boolean               expectedConflicting;

        private Builder(DependencyCoordinates coordinates, String description) {
            this.coordinates = coordinates;
            this.description = description;
        }

        Builder pomLicenseNames(List<String> pomLicenseNames) {
            this.pomLicenseNames = pomLicenseNames;
            return this;
        }

        Builder manifestAttributes(Map<String, String> manifestAttributes) {
            this.manifestAttributes = manifestAttributes;
            return this;
        }

        Builder licenseFileText(String licenseFileText) {
            this.licenseFileText = licenseFileText;
            return this;
        }

        Builder expectedLicenseIdentifier(String expectedLicenseIdentifier) {
            this.expectedLicenseIdentifier = expectedLicenseIdentifier;
            return this;
        }

        Builder expectedStatus(EvaluationStatus expectedStatus) {
            this.expectedStatus = expectedStatus;
            return this;
        }

        Builder expectedConflicting(boolean expectedConflicting) {
            this.expectedConflicting = expectedConflicting;
            return this;
        }

        FixtureDependency build() {
            return new FixtureDependency(this);
        }
    }
}
