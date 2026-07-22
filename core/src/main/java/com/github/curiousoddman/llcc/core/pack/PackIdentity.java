package com.github.curiousoddman.llcc.core.pack;

import java.util.Objects;

/**
 * A pack's location coordinate within a {@link PackSource}: its {@code id}
 * plus a raw {@code version} <em>string</em>, exactly as it appears as a
 * directory name on disk/classpath (docs/implementation-plan-packs.md
 * Phase 19; requirements-policy-packs.md §3 "Versioned", §12 "Distribution").
 *
 * <p>Deliberately a plain string, not an int: this type is shared across
 * <b>both</b> pack kinds, and while Policy Packs use a plain integer
 * version (see {@code core.policypack.PolicyPack#getVersion()}), Knowledge
 * Packs use semver-shaped versions (see {@code core.knowledgepack.KnowledgePack#getVersion()},
 * and requirements-policy-packs.md §3's own example: {@code 1.0.0, 1.1.0, 2.0.0}).
 * A {@code PackSource} doesn't know or care which kind of pack it's
 * serving — it just deals in id/version directory names — so it can't
 * assume either shape.
 *
 * <p>Not to be confused with {@code core.policypack.PackIdentity}, which
 * <em>does</em> use a typed {@code int} version: that class is a
 * resolved-lineage identity tied to {@code PolicyPack}'s actual version
 * field, used once a specific pack has already been loaded and parsed.
 * This class is a location coordinate one level below that — what you'd
 * hand to {@link PackSource#open} before any YAML has even been read.
 */
public final class PackIdentity {

    private final String id;
    private final String version;

    public PackIdentity(String id, String version) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.version = Objects.requireNonNull(version, "version must not be null");
        if (id.trim()
              .isEmpty()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (version.trim()
                   .isEmpty()) {
            throw new IllegalArgumentException("version must not be blank");
        }
    }

    public String getId() {
        return id;
    }

    public String getVersion() {
        return version;
    }

    @Override
    public String toString() {
        return id + "@" + version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PackIdentity)) {
            return false;
        }
        PackIdentity that = (PackIdentity) o;
        return id.equals(that.id) && version.equals(that.version);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, version);
    }
}
