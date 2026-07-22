package com.github.curiousoddman.llcc.core.config;

import java.util.Objects;
import java.util.Optional;

/**
 * A build-tool-agnostic reference to a Policy Pack or Knowledge Pack by id,
 * with an optional pinned version (docs/implementation-plan-packs.md Phase 20
 * item 6) — {@code LicenseCheckerConfig.getPolicyPack()}/{@code getKnowledgePacks()}'s
 * element type.
 *
 * <p>An absent {@link #getVersion()} means "resolve the latest available
 * version", via {@code core.pack.PackVersionResolver} (Phase 19) — this
 * class itself doesn't resolve anything, it's just the plain-value
 * reference a Gradle {@code Property<String>}/Maven {@code @Parameter}
 * maps into.
 */
public final class PackReference {

    private final String id;
    private final String version;

    public PackReference(String id) {
        this(id, null);
    }

    public PackReference(String id, String version) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (id.trim()
              .isEmpty()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        this.version = version;
    }

    public String getId() {
        return id;
    }

    /**
     * The pinned version, if one was specified; empty means "latest".
     */
    public Optional<String> getVersion() {
        return Optional.ofNullable(version);
    }

    @Override
    public String toString() {
        return version != null ? id + "@" + version : id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PackReference)) {
            return false;
        }
        PackReference that = (PackReference) o;
        return id.equals(that.id) && Objects.equals(version, that.version);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, version);
    }
}
