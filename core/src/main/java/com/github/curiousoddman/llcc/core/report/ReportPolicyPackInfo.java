package com.github.curiousoddman.llcc.core.report;

import java.util.List;
import java.util.Objects;

/**
 * Report-level "which policy was this run against" header info
 * (requirements-policy-packs.md §14 "policy name", "policy version"),
 * present only when the run used a Policy Pack rather than a flat
 * {@code licenses.yml} — see {@code ReportModel#getPolicyPackInfo()}.
 *
 * <p>{@link #getLineage()} is the full {@code extends} chain, root to
 * child, formatted as {@code "id@version"} strings (matching
 * {@code core.policypack.PackIdentity#toString()}'s convention) purely for
 * display — a report generator doesn't need to reconstruct or interpret
 * pack identity, just print the list.
 */
public final class ReportPolicyPackInfo {

    private final String       id;
    private final String       version;
    private final List<String> lineage;

    public ReportPolicyPackInfo(String id, String version, List<String> lineage) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.version = Objects.requireNonNull(version, "version must not be null");
        this.lineage = List.copyOf(Objects.requireNonNull(lineage, "lineage must not be null"));
    }

    public String getId() {
        return id;
    }

    public String getVersion() {
        return version;
    }

    /**
     * The full {@code extends} chain, root (topmost parent) to child (the
     * configured pack itself), as {@code "id@version"} strings. A
     * single-element list means the configured pack doesn't extend
     * anything.
     */
    public List<String> getLineage() {
        return lineage;
    }

    /**
     * Whether this pack extends at least one parent — i.e. whether an
     * "inherited from" line is worth rendering at all.
     */
    public boolean hasParents() {
        return lineage.size() > 1;
    }

    @Override
    public String toString() {
        return "ReportPolicyPackInfo{id=" + id + ", version=" + version + ", lineage=" + lineage + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportPolicyPackInfo)) {
            return false;
        }
        ReportPolicyPackInfo that = (ReportPolicyPackInfo) o;
        return id.equals(that.id) && version.equals(that.version) && lineage.equals(that.lineage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, version, lineage);
    }
}
