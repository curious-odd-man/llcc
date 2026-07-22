package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders a {@link ReportModel} as a single, self-contained HTML file (requirements.md Section 9
 * "HTML"; prompt1.md Section 4: "Avoid a heavy web framework; this is a static report file").
 *
 * <p>Styling is inlined in a {@code <style>} block and no external resources are referenced, so
 * the report opens correctly straight from the filesystem with no network access — consistent
 * with requirements.md Section 14's "no external network access by default".
 */
public final class HtmlReportGenerator implements ReportGenerator {

    @Override
    public ReportFormat getFormat() {
        return ReportFormat.HTML;
    }

    @Override
    public String generate(ReportModel model) {
        StringBuilder out = new StringBuilder();

        out.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n");
        out.append("<meta charset=\"UTF-8\">\n");
        out.append("<title>License Report</title>\n");
        out.append("<style>")
           .append(CSS)
           .append("</style>\n");
        out.append("</head>\n<body>\n");

        out.append("<h1>License Report</h1>\n");
        appendVerdict(out, model.getSummary());
        appendPolicyPackInfo(out, model);
        appendSummaryTable(out, model.getSummary());
        appendDependencyTable(out, model.getEntries());
        appendDetails(out, model.getEntries());

        out.append("</body>\n</html>\n");
        return out.toString();
    }

    private void appendPolicyPackInfo(StringBuilder out, ReportModel model) {
        model.getPolicyPackInfo()
             .ifPresent(info -> {
                 out.append("<p class=\"policy-pack\"><strong>Policy:</strong> ")
                    .append(escape(info.getId()))
                    .append(" v")
                    .append(escape(info.getVersion()))
                    .append("</p>\n");
                 if (info.hasParents()) {
                     out.append("<p class=\"policy-pack-lineage\"><strong>Inherits:</strong> ")
                        .append(escape(String.join(" \u2192 ", info.getLineage())))
                        .append("</p>\n");
                 }
             });
    }

    private void appendVerdict(StringBuilder out, ReportSummary summary) {
        String cssClass = statusClass(summary.getOverallStatus());
        out.append("<p class=\"verdict ")
           .append(cssClass)
           .append("\">Status: ")
           .append(escape(summary.getOverallStatus()
                                 .name()))
           .append("</p>\n");
    }

    private void appendSummaryTable(StringBuilder out, ReportSummary summary) {
        out.append("<h2>Summary</h2>\n<table>\n<tr><th>Status</th><th>Count</th></tr>\n");
        out.append("<tr><td>Pass</td><td>")
           .append(summary.getPassCount())
           .append("</td></tr>\n");
        out.append("<tr><td>Warning</td><td>")
           .append(summary.getWarningCount())
           .append("</td></tr>\n");
        out.append("<tr><td>Fail</td><td>")
           .append(summary.getFailCount())
           .append("</td></tr>\n");
        out.append("<tr><td>Unknown</td><td>")
           .append(summary.getUnknownCount())
           .append("</td></tr>\n");
        out.append("<tr><td><strong>Total</strong></td><td><strong>")
           .append(summary.getTotalCount())
           .append("</strong></td></tr>\n</table>\n");
    }

    private void appendDependencyTable(StringBuilder out, List<ReportEntry> entries) {
        out.append("<h2>Dependencies</h2>\n<table>\n");
        out.append("<tr><th>Dependency</th><th>Scope</th><th>Status</th><th>License</th><th>Reason</th></tr>\n");
        for (ReportEntry entry : entries) {
            out.append("<tr class=\"")
               .append(statusClass(entry.getStatus()))
               .append("\">");
            out.append("<td>")
               .append(escape(entry.getCoordinates()
                                   .toGav()))
               .append("</td>");
            out.append("<td>")
               .append(escape(entry.getScope()
                                   .name()))
               .append("</td>");
            out.append("<td>")
               .append(escape(entry.getStatus()
                                   .name()))
               .append("</td>");
            out.append("<td>")
               .append(escape(entry.getLicenseIdentifier()
                                   .orElse("Unknown")))
               .append("</td>");
            out.append("<td>")
               .append(escape(entry.getReason()))
               .append("</td>");
            out.append("</tr>\n");
        }
        out.append("</table>\n");
    }

    private void appendDetails(StringBuilder out, List<ReportEntry> entries) {
        List<ReportEntry> nonPassing = entries.stream()
                                              .filter(e -> e.getStatus() != EvaluationStatus.PASS)
                                              .collect(Collectors.toList());
        if (nonPassing.isEmpty()) {
            return;
        }

        out.append("<h2>Details</h2>\n");
        for (ReportEntry entry : nonPassing) {
            appendDetail(out, entry);
        }
    }

    private void appendDetail(StringBuilder out, ReportEntry entry) {
        out.append("<div class=\"detail ")
           .append(statusClass(entry.getStatus()))
           .append("\">\n");
        out.append("<h3>")
           .append(escape(entry.getCoordinates()
                               .toGav()))
           .append("</h3>\n<ul>\n");
        out.append("<li><strong>Status:</strong> ")
           .append(escape(entry.getStatus()
                               .name()))
           .append("</li>\n");

        StringBuilder license = new StringBuilder(entry.getLicenseIdentifier()
                                                       .orElse("Unknown"));
        entry.getLicenseSource()
             .ifPresent(source -> license.append(" (")
                                         .append(source.name())
                                         .append(')'));
        out.append("<li><strong>License:</strong> ")
           .append(escape(license.toString()))
           .append("</li>\n");

        entry.getMatchedRule()
             .ifPresent(rule ->
                     out.append("<li><strong>Matched rule:</strong> ")
                        .append(escape(rule))
                        .append("</li>\n"));
        out.append("<li><strong>Reason:</strong> ")
           .append(escape(entry.getReason()))
           .append("</li>\n");

        entry.getPolicyAttribution()
             .ifPresent(attribution -> {
                 out.append("<li><strong>Policy:</strong> ")
                    .append(escape(attribution.getPolicyId()))
                    .append(" v")
                    .append(escape(attribution.getPolicyVersion()))
                    .append("</li>\n");
                 if (attribution.isInherited()) {
                     out.append("<li><strong>Inherited from:</strong> ")
                        .append(escape(attribution.getMatchedPolicyId()))
                        .append(" v")
                        .append(escape(attribution.getMatchedPolicyVersion()))
                        .append("</li>\n");
                 }
             });

        if (!entry.getDependencyPath()
                  .isEmpty()) {
            String path = entry.getDependencyPath()
                               .stream()
                               .map(DependencyCoordinates::toGav)
                               .collect(Collectors.joining(" \u2192 ")); // " → "
            out.append("<li><strong>Dependency path:</strong> ")
               .append(escape(path))
               .append("</li>\n");
        }
        out.append("</ul>\n");

        if (!entry.getPossibleActions()
                  .isEmpty()) {
            out.append("<p><strong>Possible actions:</strong></p>\n<ul>\n");
            for (String action : entry.getPossibleActions()) {
                out.append("<li>")
                   .append(escape(action))
                   .append("</li>\n");
            }
            out.append("</ul>\n");
        }

        out.append("</div>\n");
    }

    private static String statusClass(EvaluationStatus status) {
        return "status-" + status.name()
                                 .toLowerCase(java.util.Locale.ROOT);
    }

    private static String escape(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static final String CSS = ""
            + "body{font-family:sans-serif;margin:2em;color:#1a1a1a;}"
            + "table{border-collapse:collapse;width:100%;margin-bottom:1.5em;}"
            + "th,td{border:1px solid #ccc;padding:0.4em 0.6em;text-align:left;}"
            + "th{background:#f0f0f0;}"
            + ".verdict{font-weight:bold;padding:0.5em;display:inline-block;}"
            + ".status-pass{color:#1a7f37;}"
            + ".status-warning{color:#9a6700;}"
            + ".status-unknown{color:#57606a;}"
            + ".status-fail{color:#cf222e;}"
            + ".detail{border-left:4px solid #ccc;padding:0.2em 1em;margin-bottom:1em;}"
            + ".policy-pack,.policy-pack-lineage{color:#57606a;margin:0.2em 0;}";
}
