package com.github.curiousoddman.llcc.core.dependency;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A single resolved dependency, normalized from either the Gradle or Maven
 * dependency graph (requirements.md Section 6.1, prompt1.md Section 3).
 *
 * <p>Populated by the Phase 6/7 build-tool adapters and consumed by license
 * discovery (Phase 8) and policy evaluation (Phase 4). The {@link #getPath()}
 * ancestry is what powers the "Dependency Path" section of the report
 * (requirements.md Section 7).
 */
public final class Dependency {

    private final DependencyCoordinates       coordinates;
    private final DependencyScope             scope;
    private final boolean                     direct;
    private final List<DependencyCoordinates> exclusions;
    private final List<DependencyCoordinates> path;

    private Dependency(Builder builder) {
        this.coordinates = Objects.requireNonNull(builder.coordinates, "coordinates must not be null");
        this.scope = Objects.requireNonNull(builder.scope, "scope must not be null");
        this.direct = builder.direct;
        this.exclusions = List.copyOf(builder.exclusions);
        this.path = List.copyOf(builder.path);
    }

    public DependencyCoordinates getCoordinates() {
        return coordinates;
    }

    public DependencyScope getScope() {
        return scope;
    }

    /**
     * {@code true} if this dependency is declared directly by the project,
     * {@code false} if it was pulled in transitively.
     */
    public boolean isDirect() {
        return direct;
    }

    /**
     * Coordinates excluded from this dependency's own transitive graph
     * (requirements.md Section 6.1 "support exclusions").
     */
    public List<DependencyCoordinates> getExclusions() {
        return exclusions;
    }

    /**
     * Ancestry from the root project down to (but not including) this
     * dependency, root-first, e.g. {@code [app, spring]} for {@code foo} in
     * {@code app -> spring -> foo}. Empty for direct dependencies.
     */
    public List<DependencyCoordinates> getPath() {
        return path;
    }

    public static Builder builder(DependencyCoordinates coordinates, DependencyScope scope) {
        return new Builder(coordinates, scope);
    }

    @Override
    public String toString() {
        return coordinates.toGav() + " (" + scope + (direct ? ", direct" : ", transitive") + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Dependency)) {
            return false;
        }
        Dependency that = (Dependency) o;
        return direct == that.direct
                && coordinates.equals(that.coordinates)
                && scope == that.scope
                && exclusions.equals(that.exclusions)
                && path.equals(that.path);
    }

    @Override
    public int hashCode() {
        return Objects.hash(coordinates, scope, direct, exclusions, path);
    }

    public static final class Builder {

        private final DependencyCoordinates       coordinates;
        private final DependencyScope             scope;
        private       boolean                     direct     = true;
        private       List<DependencyCoordinates> exclusions = Collections.emptyList();
        private       List<DependencyCoordinates> path       = Collections.emptyList();

        private Builder(DependencyCoordinates coordinates, DependencyScope scope) {
            this.coordinates = coordinates;
            this.scope = scope;
        }

        public Builder direct(boolean direct) {
            this.direct = direct;
            return this;
        }

        public Builder exclusions(List<DependencyCoordinates> exclusions) {
            this.exclusions = Objects.requireNonNull(exclusions, "exclusions must not be null");
            return this;
        }

        public Builder path(List<DependencyCoordinates> path) {
            this.path = Objects.requireNonNull(path, "path must not be null");
            return this;
        }

        public Dependency build() {
            return new Dependency(this);
        }
    }
}
