package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders a one-line-per-dependency summary table plus a build verdict (requirements.md
 * Section 9 "Console" example), followed by a "Details" section using the per-violation block
 * layout from Section 7 "Error Reporting" for every entry that isn't a clean {@code PASS}.
 *
 * <p>This is the format the Phase 11 plugin adapters print to the build log; it's also the format
 * that "always runs" regardless of configured {@code reportFormats} (prompt1.md Section 8).
 */
public final class ConsoleReportGenerator implements ReportGenerator {

    private static final String PASS_SYMBOL    = "\u2714"; // ✔
    private static final String WARNING_SYMBOL = "\u26A0"; // ⚠
    private static final String UNKNOWN_SYMBOL = "?";
    private static final String FAIL_SYMBOL    = "\u2716"; // ✖

    @Override
    public ReportFormat getFormat() {
        return ReportFormat.CONSOLE;
    }

    @Override
    public String generate(ReportModel model) {
        List<ReportEntry> entries = model.getEntries();
        StringBuilder     out     = new StringBuilder();

        appendTable(out, entries);
        out.append('\n');
        appendVerdict(out, model.getSummary());
        appendPolicyPackInfo(out, model);
        appendDetails(out, entries);

        return out.toString();
    }

    private void appendPolicyPackInfo(StringBuilder out, ReportModel model) {
        model.getPolicyPackInfo()
             .ifPresent(info -> {
                 out.append('\n');
                 out.append("Policy: ")
                    .append(info.getId())
                    .append(" v")
                    .append(info.getVersion())
                    .append('\n');
                 if (info.hasParents()) {
                     out.append("Inherits: ")
                        .append(String.join(" -> ", info.getLineage()))
                        .append('\n');
                 }
             });
    }

    private void appendTable(StringBuilder out, List<ReportEntry> entries) {
        int nameWidth = entries.stream()
                               .mapToInt(e -> e.getCoordinates()
                                               .getArtifactId()
                                               .length())
                               .max()
                               .orElse(0);
        for (ReportEntry entry : entries) {
            out.append(symbolFor(entry.getStatus()))
               .append(' ')
               .append(pad(entry.getCoordinates()
                                .getArtifactId(), nameWidth))
               .append("  ")
               .append(entry.getLicenseIdentifier()
                            .orElse("Unknown"))
               .append('\n');
        }
    }

    private void appendVerdict(StringBuilder out, ReportSummary summary) {
        out.append(summary.hasFailures() ? "Build failed" : "Build passed")
           .append('\n');
        out.append('\n');
        appendCountLine(out, summary.getFailCount(), "incompatible license");
        appendCountLine(out, summary.getUnknownCount(), "unknown license");
        appendCountLine(out, summary.getWarningCount(), "license flagged for review");
    }

    private void appendCountLine(StringBuilder out, long count, String singularNoun) {
        if (count == 0) {
            return;
        }
        out.append(count)
           .append(' ')
           .append(singularNoun);
        if (count != 1) {
            out.append('s');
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

        out.append('\n')
           .append("Details")
           .append('\n')
           .append("=======")
           .append('\n');
        for (ReportEntry entry : nonPassing) {
            appendDetail(out, entry);
        }
    }

    private void appendDetail(StringBuilder out, ReportEntry entry) {
        out.append('\n');
        out.append("Dependency")
           .append('\n')
           .append('\n');
        out.append(entry.getCoordinates()
                        .toGav())
           .append('\n')
           .append('\n');

        out.append("License")
           .append('\n')
           .append('\n');
        out.append(entry.getLicenseIdentifier()
                        .orElse("Unknown"))
           .append('\n')
           .append('\n');

        out.append("Reason")
           .append('\n')
           .append('\n');
        out.append(entry.getReason())
           .append('\n');

        entry.getPolicyAttribution()
             .ifPresent(attribution -> {
                 out.append('\n')
                    .append("Policy")
                    .append('\n')
                    .append('\n');
                 out.append(attribution.getPolicyId())
                    .append(" v")
                    .append(attribution.getPolicyVersion())
                    .append('\n');
                 if (attribution.isInherited()) {
                     out.append("(rule inherited from ")
                        .append(attribution.getMatchedPolicyId())
                        .append(" v")
                        .append(attribution.getMatchedPolicyVersion())
                        .append(")\n");
                 }
             });

        if (!entry.getDependencyPath()
                  .isEmpty()) {
            out.append('\n')
               .append("Dependency Path")
               .append('\n')
               .append('\n');
            appendTree(out, entry.getDependencyPath());
        }

        if (!entry.getPossibleActions()
                  .isEmpty()) {
            out.append('\n')
               .append("Possible Actions")
               .append('\n')
               .append('\n');
            for (String action : entry.getPossibleActions()) {
                out.append("- ")
                   .append(action)
                   .append('\n');
            }
        }
    }

    private void appendTree(StringBuilder out, List<DependencyCoordinates> path) {
        out.append(path.get(0)
                       .getArtifactId())
           .append('\n');
        for (int i = 1; i < path.size(); i++) {
            String indent = " ".repeat(1 + (i - 1) * 5);
            out.append(indent)
               .append("\u2514\u2500\u2500 ")
               .append(path.get(i)
                           .getArtifactId())
               .append('\n');
        }
    }

    private static String symbolFor(EvaluationStatus status) {
        switch (status) {
            case PASS:
                return PASS_SYMBOL;
            case WARNING:
                return WARNING_SYMBOL;
            case UNKNOWN:
                return UNKNOWN_SYMBOL;
            case FAIL:
            default:
                return FAIL_SYMBOL;
        }
    }

    private static String pad(String value, int width) {
        if (value.length() >= width) {
            return value;
        }
        StringBuilder padded = new StringBuilder(value);
        while (padded.length() < width) {
            padded.append(' ');
        }
        return padded.toString();
    }
}
