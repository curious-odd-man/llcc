package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.license.License;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Result of running every {@link LicenseDiscoverySource} for one dependency
 * (requirements.md §6.2 conflict reporting; steps.md Phase 8 step 7
 * "Conflict resolution").
 */
public final class DiscoveryResult {

    private final Dependency    dependency;
    private final List<License> candidates;
    private final License       resolvedLicense;
    private final boolean       conflicting;

    public DiscoveryResult(Dependency dependency, List<License> candidates) {
        this.dependency = Objects.requireNonNull(dependency, "dependency must not be null");
        Objects.requireNonNull(candidates, "candidates must not be null");
        this.candidates = List.copyOf(candidates);
        this.resolvedLicense = this.candidates.isEmpty() ? null : this.candidates.get(0);
        this.conflicting = computeConflicting(this.candidates);
    }

    private static boolean computeConflicting(List<License> candidates) {
        if (candidates.size() < 2) {
            return false;
        }
        long distinctIdentifiers = candidates.stream()
                                             .map(license -> license.getIdentifier()
                                                                    .toLowerCase(Locale.ROOT))
                                             .distinct()
                                             .count();
        return distinctIdentifiers > 1;
    }

    public Dependency getDependency() {
        return dependency;
    }

    /**
     * Every candidate license found, one per source that matched, in
     * descending priority order (the order {@link DefaultLicenseDiscoveryEngine}
     * ran its sources in). Empty if nothing was found at all.
     */
    public List<License> getCandidates() {
        return candidates;
    }

    /**
     * The highest-priority candidate — what policy evaluation should use.
     * Empty if no source found anything.
     */
    public Optional<License> getResolvedLicense() {
        return Optional.ofNullable(resolvedLicense);
    }

    /**
     * {@code true} if two or more sources found licenses with different
     * normalized identifiers (case-insensitive) for this dependency —
     * worth surfacing in a report even though {@link #getResolvedLicense()}
     * still deterministically picks the highest-priority one.
     */
    public boolean isConflicting() {
        return conflicting;
    }

    /**
     * Convenience: the source-tagged identifiers of every candidate, for
     * report rendering (e.g. {@code "Apache-2.0 (MAVEN_POM), GPL-3.0 (JAR_MANIFEST)"}).
     */
    public List<String> describeCandidates() {
        return candidates.stream()
                         .map(license -> license.getIdentifier() + " (" + license.getSource() + ")")
                         .collect(Collectors.toList());
    }

    @Override
    public String toString() {
        return "DiscoveryResult{"
                + "dependency=" + dependency.getCoordinates()
                                            .toGav()
                + ", resolvedLicense=" + (resolvedLicense == null ? "none" : resolvedLicense.getIdentifier())
                + ", conflicting=" + conflicting
                + ", candidates=" + candidates.size()
                + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DiscoveryResult)) {
            return false;
        }
        DiscoveryResult that = (DiscoveryResult) o;
        return conflicting == that.conflicting
                && dependency.equals(that.dependency)
                && candidates.equals(that.candidates);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dependency, candidates, conflicting);
    }
}
