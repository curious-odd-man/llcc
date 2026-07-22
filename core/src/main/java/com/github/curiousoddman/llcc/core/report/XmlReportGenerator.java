package com.github.curiousoddman.llcc.core.report;

import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Objects;

/**
 * Renders a {@link ReportModel} as XML using a plain StAX writer (requirements.md Section 9
 * "XML"; prompt1.md Section 4: "avoid pulling in a heavy XML binding framework for a simple
 * report; StAX writer is enough").
 *
 * <p>StAX doesn't pretty-print by default, so indentation is written by hand via
 * {@link #newLine(XMLStreamWriter, int)} between elements, keeping output stable and
 * human-readable without an extra dependency.
 */
public final class XmlReportGenerator implements ReportGenerator {

    private static final String INDENT_UNIT = "  ";

    @Override
    public ReportFormat getFormat() {
        return ReportFormat.XML;
    }

    @Override
    public String generate(ReportModel model) {
        Objects.requireNonNull(model, "model must not be null");

        StringWriter out = new StringWriter();
        try {
            XMLStreamWriter writer = XMLOutputFactory.newInstance()
                                                     .createXMLStreamWriter(out);
            writer.writeStartDocument("UTF-8", "1.0");
            newLine(writer, 0);

            writer.writeStartElement("report");
            writer.writeAttribute("status", model.getSummary()
                                                 .getOverallStatus()
                                                 .name());

            writeSummary(writer, model.getSummary());
            if (model.getPolicyPackInfo()
                     .isPresent()) {
                writePolicyPackInfo(writer, model.getPolicyPackInfo()
                                                 .get());
            }
            writeDependencies(writer, model.getEntries());

            newLine(writer, 0);
            writer.writeEndElement(); // report
            writer.writeEndDocument();
            writer.flush();
            writer.close();
        } catch (XMLStreamException e) {
            throw new ReportGenerationException("Failed to render XML report", e);
        }
        return out.toString();
    }

    private void writePolicyPackInfo(XMLStreamWriter writer, ReportPolicyPackInfo info) throws XMLStreamException {
        newLine(writer, 1);
        writer.writeStartElement("policyPack");
        writer.writeAttribute("id", info.getId());
        writer.writeAttribute("version", info.getVersion());
        for (String ancestor : info.getLineage()) {
            newLine(writer, 2);
            writeTextElement(writer, "lineage", ancestor);
        }
        newLine(writer, 1);
        writer.writeEndElement(); // policyPack
    }

    private void writeSummary(XMLStreamWriter writer, ReportSummary summary) throws XMLStreamException {
        newLine(writer, 1);
        writer.writeEmptyElement("summary");
        writer.writeAttribute("total", Long.toString(summary.getTotalCount()));
        writer.writeAttribute("pass", Long.toString(summary.getPassCount()));
        writer.writeAttribute("warning", Long.toString(summary.getWarningCount()));
        writer.writeAttribute("fail", Long.toString(summary.getFailCount()));
        writer.writeAttribute("unknown", Long.toString(summary.getUnknownCount()));
    }

    private void writeDependencies(XMLStreamWriter writer, List<ReportEntry> entries) throws XMLStreamException {
        newLine(writer, 1);
        if (entries.isEmpty()) {
            writer.writeEmptyElement("dependencies");
            return;
        }
        writer.writeStartElement("dependencies");
        for (ReportEntry entry : entries) {
            writeDependency(writer, entry);
        }
        newLine(writer, 1);
        writer.writeEndElement(); // dependencies
    }

    private void writeDependency(XMLStreamWriter writer, ReportEntry entry) throws XMLStreamException {
        newLine(writer, 2);
        writer.writeStartElement("dependency");
        writer.writeAttribute("gav", entry.getCoordinates()
                                          .toGav());
        writer.writeAttribute("scope", entry.getScope()
                                            .name());
        writer.writeAttribute("direct", Boolean.toString(entry.isDirect()));
        writer.writeAttribute("status", entry.getStatus()
                                             .name());

        if (entry.getLicenseIdentifier()
                 .isPresent()) {
            newLine(writer, 3);
            writer.writeEmptyElement("license");
            writer.writeAttribute("identifier", entry.getLicenseIdentifier()
                                                     .get());
            entry.getLicenseSource()
                 .ifPresent(source -> {
                     try {
                         writer.writeAttribute("source", source.name());
                     } catch (XMLStreamException e) {
                         throw new ReportGenerationException("Failed to write license source attribute", e);
                     }
                 });
        }

        if (entry.getMatchedRule()
                 .isPresent()) {
            newLine(writer, 3);
            writeTextElement(writer, "matchedRule", entry.getMatchedRule()
                                                         .get());
        }

        newLine(writer, 3);
        writeTextElement(writer, "reason", entry.getReason());

        if (entry.getPolicyAttribution()
                 .isPresent()) {
            newLine(writer, 3);
            writePolicyAttribution(writer, entry.getPolicyAttribution()
                                                .get());
        }

        if (!entry.getDependencyPath()
                  .isEmpty()) {
            newLine(writer, 3);
            writer.writeStartElement("dependencyPath");
            for (DependencyCoordinates coordinates : entry.getDependencyPath()) {
                newLine(writer, 4);
                writeTextElement(writer, "node", coordinates.toGav());
            }
            newLine(writer, 3);
            writer.writeEndElement(); // dependencyPath
        }

        if (!entry.getPossibleActions()
                  .isEmpty()) {
            newLine(writer, 3);
            writer.writeStartElement("possibleActions");
            for (String action : entry.getPossibleActions()) {
                newLine(writer, 4);
                writeTextElement(writer, "action", action);
            }
            newLine(writer, 3);
            writer.writeEndElement(); // possibleActions
        }

        newLine(writer, 2);
        writer.writeEndElement(); // dependency
    }

    private void writePolicyAttribution(XMLStreamWriter writer, ReportPolicyAttribution attribution) throws XMLStreamException {
        writer.writeEmptyElement("policyAttribution");
        writer.writeAttribute("policyId", attribution.getPolicyId());
        writer.writeAttribute("policyVersion", attribution.getPolicyVersion());
        writer.writeAttribute("matchedPolicyId", attribution.getMatchedPolicyId());
        writer.writeAttribute("matchedPolicyVersion", attribution.getMatchedPolicyVersion());
        writer.writeAttribute("inherited", Boolean.toString(attribution.isInherited()));
    }

    private void writeTextElement(XMLStreamWriter writer, String name, String text) throws XMLStreamException {
        writer.writeStartElement(name);
        writer.writeCharacters(text);
        writer.writeEndElement();
    }

    private void newLine(XMLStreamWriter writer, int depth) throws XMLStreamException {
        writer.writeCharacters("\n" + INDENT_UNIT.repeat(depth));
    }
}
