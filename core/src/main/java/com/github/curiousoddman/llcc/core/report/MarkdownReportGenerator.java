package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders a {@link ReportModel} as Markdown using a hand-rolled string builder (requirements.md
 * Section 9 "Markdown"; prompt1.md Section 4: "Hand-rolled string builder ... simple enough not
 * to need a library").
 *
 * <p>Produces a summary table plus one row per dependency, followed by an expanded "Details"
 * section (mirroring requirements.md Section 7) for every entry that isn't a clean {@code PASS}.
 */
public final class MarkdownReportGenerator implements ReportGenerator {

    @Override
    public ReportFormat getFormat() {
        return ReportFormat.MARKDOWN;
    }

    @Override
    public String generate(ReportModel model) {
        StringBuilder out = new StringBuilder();

        out.append("# License Report")
           .append("\n\n");
        out.append("**Status:** ")
           .append(model.getSummary()
                        .getOverallStatus()
                        .name())
           .append("\n\n");
        model.getPolicyPackInfo()
             .ifPresent(info -> {
                 out.append("**Policy:** ")
                    .append(info.getId())
                    .append(" v")
                    .append(info.getVersion())
                    .append("\n\n");
                 if (info.hasParents()) {
                     out.append("**Inherits:** ")
                        .append(String.join(" -> ", info.getLineage()))
                        .append("\n\n");
                 }
             });

        appendSummaryTable(out, model.getSummary());
        appendDependencyTable(out, model.getEntries());
        appendDetails(out, model.getEntries());

        return out.toString();
    }

    private void appendSummaryTable(StringBuilder out, ReportSummary summary) {
        out.append("## Summary")
           .append("\n\n");
        out.append("| Status | Count |")
           .append('\n');
        out.append("|---|---|")
           .append('\n');
        out.append("| Pass | ")
           .append(summary.getPassCount())
           .append(" |")
           .append('\n');
        out.append("| Warning | ")
           .append(summary.getWarningCount())
           .append(" |")
           .append('\n');
        out.append("| Fail | ")
           .append(summary.getFailCount())
           .append(" |")
           .append('\n');
        out.append("| Unknown | ")
           .append(summary.getUnknownCount())
           .append(" |")
           .append('\n');
        out.append("| **Total** | **")
           .append(summary.getTotalCount())
           .append("** |")
           .append("\n\n");
    }

    private void appendDependencyTable(StringBuilder out, List<ReportEntry> entries) {
        out.append("## Dependencies")
           .append("\n\n");
        out.append("| Dependency | Scope | Status | License | Reason |")
           .append('\n');
        out.append("|---|---|---|---|---|")
           .append('\n');
        for (ReportEntry entry : entries) {
            out.append("| ")
               .append(entry.getCoordinates()
                            .toGav())
               .append(" | ")
               .append(entry.getScope()
                            .name())
               .append(" | ")
               .append(entry.getStatus()
                            .name())
               .append(" | ")
               .append(entry.getLicenseIdentifier()
                            .orElse("Unknown"))
               .append(" | ")
               .append(escapeCell(entry.getReason()))
               .append(" |")
               .append('\n');
        }
        out.append('\n');
    }

    private void appendDetails(StringBuilder out, List<ReportEntry> entries) {
        List<ReportEntry> nonPassing = entries.stream()
                                              .filter(e -> e.getStatus() != EvaluationStatus.PASS)
                                              .collect(Collectors.toList());
        if (nonPassing.isEmpty()) {
            return;
        }

        out.append("## Details")
           .append("\n\n");
        for (ReportEntry entry : nonPassing) {
            appendDetail(out, entry);
        }
    }

    private void appendDetail(StringBuilder out, ReportEntry entry) {
        out.append("### ")
           .append(entry.getCoordinates()
                        .toGav())
           .append("\n\n");
        out.append("- **Status:** ")
           .append(entry.getStatus()
                        .name())
           .append('\n');
        out.append("- **License:** ")
           .append(entry.getLicenseIdentifier()
                        .orElse("Unknown"));
        entry.getLicenseSource()
             .ifPresent(source -> out.append(" (")
                                     .append(source.name())
                                     .append(')'));
        out.append('\n');
        entry.getMatchedRule()
             .ifPresent(rule -> out.append("- **Matched rule:** ")
                                   .append(rule)
                                   .append('\n'));
        out.append("- **Reason:** ")
           .append(entry.getReason())
           .append('\n');

        entry.getPolicyAttribution()
             .ifPresent(attribution -> {
                 out.append("- **Policy:** ")
                    .append(attribution.getPolicyId())
                    .append(" v")
                    .append(attribution.getPolicyVersion())
                    .append('\n');
                 if (attribution.isInherited()) {
                     out.append("- **Inherited from:** ")
                        .append(attribution.getMatchedPolicyId())
                        .append(" v")
                        .append(attribution.getMatchedPolicyVersion())
                        .append('\n');
                 }
             });

        if (!entry.getDependencyPath()
                  .isEmpty()) {
            String path = entry.getDependencyPath()
                               .stream()
                               .map(DependencyCoordinates::toGav)
                               .collect(Collectors.joining(" \u2192 ")); // " → "
            out.append("- **Dependency path:** ")
               .append(path)
               .append('\n');
        }

        if (!entry.getPossibleActions()
                  .isEmpty()) {
            out.append("- **Possible actions:**")
               .append('\n');
            for (String action : entry.getPossibleActions()) {
                out.append("  - ")
                   .append(action)
                   .append('\n');
            }
        }

        out.append('\n');
    }

    private static String escapeCell(String value) {
        return value.replace("|", "\\|")
                    .replace("\n", " ")
                    .replace("\r", " ");
    }
}
