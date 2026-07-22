package com.github.curiousoddman.llc.core.report;

import com.github.curiousoddman.llc.core.evaluation.EvaluationStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The complete, stable model for one report (steps.md Phase 9 "Reporting Model").
 *
 * <p>This is the single shape every Phase 10 {@code ReportGenerator} implementation
 * (console/JSON/XML/Markdown/HTML, prompt1.md Section 8) renders from — none of them touches
 * {@link com.github.curiousoddman.llc.core.evaluation.EvaluationResult},
 * {@code core.policy}, or {@code core.discovery} types directly. That keeps every format
 * consistent by construction and means adding a new format never needs new plumbing back through
 * earlier pipeline stages.
 *
 * <p><b>Determinism (requirements.md Section 14 "Deterministic results" / Section 16 "Deterministic
 * behavior"):</b> {@link #getEntries()} is
 * always sorted the same way regardless of input order — by GAV, matching
 * {@link com.github.curiousoddman.llc.core.evaluation.EvaluationResult}'s own ordering — and this
 * model intentionally carries no wall-clock timestamp or other non-reproducible field. Identical
 * evaluation input therefore always produces byte-identical report output in every format.
 */
public final class ReportModel {

    private final ReportSummary        summary;
    private final List<ReportEntry>    entries;
    private final ReportPolicyPackInfo policyPackInfo;

    public ReportModel(ReportSummary summary, List<ReportEntry> entries) {
        this(summary, entries, null);
    }

    /**
     * Full constructor, additionally carrying report-level "which Policy
     * Pack was this run against" header info (docs/implementation-plan-packs.md
     * Phase 20). {@code policyPackInfo} is {@code null} for every
     * flat-{@code licenses.yml} run — see {@link #getPolicyPackInfo()}.
     */
    public ReportModel(ReportSummary summary, List<ReportEntry> entries, ReportPolicyPackInfo policyPackInfo) {
        this.summary = Objects.requireNonNull(summary, "summary must not be null");
        Objects.requireNonNull(entries, "entries must not be null");

        List<ReportEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(e -> e.getCoordinates()
                                               .toGav()));
        this.entries = Collections.unmodifiableList(sorted);
        this.policyPackInfo = policyPackInfo;
    }

    public ReportSummary getSummary() {
        return summary;
    }

    /**
     * Every evaluated dependency, sorted by GAV for deterministic output.
     */
    public List<ReportEntry> getEntries() {
        return entries;
    }

    public List<ReportEntry> getEntriesWithStatus(EvaluationStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        List<ReportEntry> matching = new ArrayList<>();
        for (ReportEntry entry : entries) {
            if (entry.getStatus() == status) {
                matching.add(entry);
            }
        }
        return Collections.unmodifiableList(matching);
    }

    /**
     * Report-level "which Policy Pack was this run against" header info
     * (requirements-policy-packs.md §14), present only when the run used a
     * Policy Pack rather than a flat {@code licenses.yml}.
     */
    public Optional<ReportPolicyPackInfo> getPolicyPackInfo() {
        return Optional.ofNullable(policyPackInfo);
    }

    @Override
    public String toString() {
        return "ReportModel{summary=" + summary + ", entries=" + entries.size() + '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportModel)) {
            return false;
        }
        ReportModel that = (ReportModel) o;
        return summary.equals(that.summary) && entries.equals(that.entries)
                && Objects.equals(policyPackInfo, that.policyPackInfo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(summary, entries, policyPackInfo);
    }
}
