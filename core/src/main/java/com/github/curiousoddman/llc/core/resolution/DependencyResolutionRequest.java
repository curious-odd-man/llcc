package com.github.curiousoddman.llc.core.resolution;

import com.github.curiousoddman.llc.core.dependency.DependencyScope;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * What to resolve, in build-tool-agnostic terms (requirements.md §6.1
 * "Configurable inclusion/exclusion").
 *
 * <p>Deliberately narrow — just the scope filter — rather than reusing
 * {@code core.config.LicenseCheckerConfig} wholesale: a resolver has no
 * business knowing about {@code policyFile}, {@code reportFormats}, or
 * {@code overrides}. Whichever plugin adapter builds this (Gradle in
 * Phase 6, Maven in Phase 7) is responsible for projecting the relevant
 * slice of its config into this type.
 *
 * <p>{@link #includes(DependencyScope)} defines the shared filtering
 * semantics both adapters must apply identically (prompt1.md §9): empty
 * {@link #getIncludeScopes()} means "all scopes", and
 * {@link #getExcludeScopes()} wins if a scope appears in both lists.
 */
public final class DependencyResolutionRequest {

    private final List<DependencyScope> includeScopes;
    private final List<DependencyScope> excludeScopes;

    private DependencyResolutionRequest(Builder builder) {
        this.includeScopes = Collections.unmodifiableList(new ArrayList<>(builder.includeScopes));
        this.excludeScopes = Collections.unmodifiableList(new ArrayList<>(builder.excludeScopes));
    }

    /**
     * Scopes to resolve. Empty means "all supported scopes"
     * (mirrors {@code core.config.LicenseCheckerConfig#getIncludeScopes()}).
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
     * Whether a dependency in the given scope should be resolved under
     * this request: not excluded, and either no include filter is set or
     * the scope is explicitly included.
     */
    public boolean includes(DependencyScope scope) {
        Objects.requireNonNull(scope, "scope must not be null");
        if (excludeScopes.contains(scope)) {
            return false;
        }
        return includeScopes.isEmpty() || includeScopes.contains(scope);
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * A request with no scope filtering at all: every supported scope is
     * resolved.
     */
    public static DependencyResolutionRequest allScopes() {
        return builder().build();
    }

    @Override
    public String toString() {
        return "DependencyResolutionRequest{includeScopes=" + includeScopes + ", excludeScopes=" + excludeScopes + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DependencyResolutionRequest)) {
            return false;
        }
        DependencyResolutionRequest that = (DependencyResolutionRequest) o;
        return includeScopes.equals(that.includeScopes) && excludeScopes.equals(that.excludeScopes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(includeScopes, excludeScopes);
    }

    public static final class Builder {

        private List<DependencyScope> includeScopes = Collections.emptyList();
        private List<DependencyScope> excludeScopes = Collections.emptyList();

        private Builder() {
        }

        public Builder includeScopes(List<DependencyScope> includeScopes) {
            this.includeScopes = Objects.requireNonNull(includeScopes, "includeScopes must not be null");
            return this;
        }

        public Builder excludeScopes(List<DependencyScope> excludeScopes) {
            this.excludeScopes = Objects.requireNonNull(excludeScopes, "excludeScopes must not be null");
            return this;
        }

        public DependencyResolutionRequest build() {
            return new DependencyResolutionRequest(this);
        }
    }
}
