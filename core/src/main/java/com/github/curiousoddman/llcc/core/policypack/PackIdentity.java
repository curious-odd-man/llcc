package com.github.curiousoddman.llcc.core.policypack;

import java.util.Objects;

/**
 * A Policy Pack's identity — {@code id} + {@code version} — as it appears
 * in a {@link ResolvedPolicyPack}'s {@code lineage} (requirements-policy-packs.md
 * §14 "policy name, version, inherited policy"). Deliberately just this pair,
 * not the whole {@link PolicyPack}: lineage entries are for report display
 * and attribution, not for re-resolving anything.
 */
public final class PackIdentity {

    private final String id;
    private final int    version;

    public PackIdentity(String id, int version) {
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

    public int getVersion() {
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
        return version == that.version && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, version);
    }
}
