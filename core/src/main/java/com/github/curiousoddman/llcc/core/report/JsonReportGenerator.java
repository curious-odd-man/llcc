package com.github.curiousoddman.llcc.core.report;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Renders a {@link ReportModel} as pretty-printed JSON (requirements.md Section 9 "JSON",
 * prompt1.md Section 4: Jackson {@code jackson-databind}).
 *
 * <p>Field order is controlled explicitly via {@link LinkedHashMap} rather than relying on
 * reflection over {@code core.report} DTOs, so output stays stable regardless of getter
 * declaration order or Jackson version behavior (requirements.md Section 14 "Deterministic results").
 */
public final class JsonReportGenerator implements ReportGenerator {

    private final ObjectMapper objectMapper;

    public JsonReportGenerator() {
        this(new ObjectMapper());
    }

    public JsonReportGenerator(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public ReportFormat getFormat() {
        return ReportFormat.JSON;
    }

    @Override
    public String generate(ReportModel model) {
        Objects.requireNonNull(model, "model must not be null");

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("status", model.getSummary()
                                .getOverallStatus()
                                .name());
        root.put("summary", summaryNode(model.getSummary()));
        model.getPolicyPackInfo()
             .ifPresent(info -> root.put("policyPack", policyPackNode(info)));
        root.put("dependencies", model.getEntries()
                                      .stream()
                                      .map(this::entryNode)
                                      .collect(Collectors.toList()));

        try {
            return objectMapper.writerWithDefaultPrettyPrinter()
                               .writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new ReportGenerationException("Failed to render JSON report", e);
        }
    }

    private Map<String, Object> policyPackNode(ReportPolicyPackInfo info) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", info.getId());
        node.put("version", info.getVersion());
        node.put("lineage", info.getLineage());
        return node;
    }

    private Map<String, Object> summaryNode(ReportSummary summary) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("total", summary.getTotalCount());
        node.put("pass", summary.getPassCount());
        node.put("warning", summary.getWarningCount());
        node.put("fail", summary.getFailCount());
        node.put("unknown", summary.getUnknownCount());
        return node;
    }

    private Map<String, Object> entryNode(ReportEntry entry) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("dependency", entry.getCoordinates()
                                    .toGav());
        node.put("scope", entry.getScope()
                               .name());
        node.put("direct", entry.isDirect());
        node.put("status", entry.getStatus()
                                .name());
        node.put("license", entry.getLicenseIdentifier()
                                 .orElse(null));
        node.put("licenseSource", entry.getLicenseSource()
                                       .map(Enum::name)
                                       .orElse(null));
        node.put("matchedRule", entry.getMatchedRule()
                                     .orElse(null));
        node.put("reason", entry.getReason());
        node.put("dependencyPath", entry.getDependencyPath()
                                        .stream()
                                        .map(DependencyCoordinates::toGav)
                                        .collect(Collectors.toList()));
        node.put("possibleActions", entry.getPossibleActions());
        entry.getPolicyAttribution()
             .ifPresent(attribution -> node.put("policyAttribution", attributionNode(attribution)));
        return node;
    }

    private Map<String, Object> attributionNode(ReportPolicyAttribution attribution) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("policyId", attribution.getPolicyId());
        node.put("policyVersion", attribution.getPolicyVersion());
        node.put("matchedPolicyId", attribution.getMatchedPolicyId());
        node.put("matchedPolicyVersion", attribution.getMatchedPolicyVersion());
        node.put("inherited", attribution.isInherited());
        return node;
    }
}
