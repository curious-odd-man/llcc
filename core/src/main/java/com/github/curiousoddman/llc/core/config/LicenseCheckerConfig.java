package com.github.curiousoddman.llc.core.config;

import com.github.curiousoddman.llc.core.dependency.DependencyScope;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Build-tool-agnostic configuration for a license check run
 * (requirements.md Section 8), mirroring the DSL/XML surface described
 * there for both build tools:
 *
 * <pre>{@code
 * licenseChecker {
 *     projectLicense.set("Apache-2.0")
 *     policyFile.set(file("licenses.yml"))
 *     failOnUnknown.set(true)
 *     includeScopes.set(listOf("compile", "runtime"))
 *     reportFormats.set(listOf("json", "html"))
 * }
 * }</pre>
 *
 * <p>Both plugin adapters (Phase 11) map their native config representation
 * (Gradle {@code Property}/{@code ListProperty}, Maven {@code @Parameter})
 * into this single object before invoking the shared engine, so that
 * behavior is identical across Gradle and Maven by construction
 * (prompt1.md Section 9).
 */
public final class LicenseCheckerConfig {

    private final String projectLicense;
    private final Path policyFile;
    private final boolean failOnUnknown;
    private final List<DependencyScope> includeScopes;
    private final List<DependencyScope> excludeScopes;
    private final List<String> reportFormats;
    private final Map<String, OverrideConfig> overrides;

    private LicenseCheckerConfig(Builder builder) {
        this.projectLicense = builder.projectLicense;
        this.policyFile = builder.policyFile;
        this.failOnUnknown = builder.failOnUnknown;
        this.includeScopes = Collections.unmodifiableList(new ArrayList<>(builder.includeScopes));
        this.excludeScopes = Collections.unmodifiableList(new ArrayList<>(builder.excludeScopes));
        this.reportFormats = Collections.unmodifiableList(new ArrayList<>(builder.reportFormats));
        this.overrides = Collections.unmodifiableMap(new LinkedHashMap<>(builder.overrides));
    }

    /**
     * The consuming project's own SPDX license identifier, used by the
     * (future) compatibility matrix (requirements.md Section 6.5) to reason
     * about e.g. copyleft obligations relative to the project's license.
     */
    public Optional<String> getProjectLicense() {
        return Optional.ofNullable(projectLicense);
    }

    /**
     * Path to the user-authored {@code licenses.yml} policy file
     * (requirements.md Section 6.4). v1 has no bundled policy, so this is
     * required at the point the engine actually runs, even though it may
     * be absent while a config object is being assembled.
     */
    public Optional<Path> getPolicyFile() {
        return Optional.ofNullable(policyFile);
    }

    /**
     * Whether a dependency with no license the policy engine can match
     * against should fail the build (requirements.md Section 6.4
     * {@code unknown: fail}).
     */
    public boolean isFailOnUnknown() {
        return failOnUnknown;
    }

    /**
     * Scopes to evaluate. Empty means "all supported scopes"
     * (requirements.md Section 6.1).
     */
    public List<DependencyScope> getIncludeScopes() {
        return includeScopes;
    }

    /**
     * Scopes to skip even if matched by {@link #getIncludeScopes()}.
     */
    public List<DependencyScope> getExcludeScopes() {
        return excludeScopes;
    }

    /**
     * Requested report formats, e.g. {@code ["json", "html"]}
     * (requirements.md Section 6.7). Console is always produced in addition
     * to whatever is listed here (prompt1.md Section 8).
     */
    public List<String> getReportFormats() {
        return reportFormats;
    }

    /**
     * Manual overrides keyed by {@code group:artifact}
     * (requirements.md Section 6.6).
     */
    public Map<String, OverrideConfig> getOverrides() {
        return overrides;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LicenseCheckerConfig)) {
            return false;
        }
        LicenseCheckerConfig that = (LicenseCheckerConfig) o;
        return failOnUnknown == that.failOnUnknown
                && Objects.equals(projectLicense, that.projectLicense)
                && Objects.equals(policyFile, that.policyFile)
                && includeScopes.equals(that.includeScopes)
                && excludeScopes.equals(that.excludeScopes)
                && reportFormats.equals(that.reportFormats)
                && overrides.equals(that.overrides);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectLicense, policyFile, failOnUnknown, includeScopes, excludeScopes,
                reportFormats, overrides);
    }

    @Override
    public String toString() {
        return "LicenseCheckerConfig{"
                + "projectLicense=" + projectLicense
                + ", policyFile=" + policyFile
                + ", failOnUnknown=" + failOnUnknown
                + ", includeScopes=" + includeScopes
                + ", excludeScopes=" + excludeScopes
                + ", reportFormats=" + reportFormats
                + ", overrides=" + overrides.keySet()
                + '}';
    }

    public static final class Builder {

        private String projectLicense;
        private Path policyFile;
        private boolean failOnUnknown;
        private List<DependencyScope> includeScopes = Collections.emptyList();
        private List<DependencyScope> excludeScopes = Collections.emptyList();
        private List<String> reportFormats = Collections.emptyList();
        private Map<String, OverrideConfig> overrides = Collections.emptyMap();

        private Builder() {
        }

        public Builder projectLicense(String projectLicense) {
            this.projectLicense = projectLicense;
            return this;
        }

        public Builder policyFile(Path policyFile) {
            this.policyFile = policyFile;
            return this;
        }

        public Builder failOnUnknown(boolean failOnUnknown) {
            this.failOnUnknown = failOnUnknown;
            return this;
        }

        public Builder includeScopes(List<DependencyScope> includeScopes) {
            this.includeScopes = Objects.requireNonNull(includeScopes, "includeScopes must not be null");
            return this;
        }

        public Builder excludeScopes(List<DependencyScope> excludeScopes) {
            this.excludeScopes = Objects.requireNonNull(excludeScopes, "excludeScopes must not be null");
            return this;
        }

        public Builder reportFormats(List<String> reportFormats) {
            this.reportFormats = Objects.requireNonNull(reportFormats, "reportFormats must not be null");
            return this;
        }

        public Builder overrides(Map<String, OverrideConfig> overrides) {
            this.overrides = Objects.requireNonNull(overrides, "overrides must not be null");
            return this;
        }

        public LicenseCheckerConfig build() {
            return new LicenseCheckerConfig(this);
        }
    }
}
