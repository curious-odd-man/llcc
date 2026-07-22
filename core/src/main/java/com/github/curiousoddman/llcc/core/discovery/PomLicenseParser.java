package com.github.curiousoddman.llcc.core.discovery;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracts {@code <licenses><license><name>} text values from a Maven POM file (steps.md
 * Phase 11: populating a real {@link LicenseDiscoveryContext#getPomLicenseNames()} from an
 * actual resolved artifact's own POM).
 *
 * <p>Plain {@code javax.xml.parsers} DOM parsing — no Maven model/API dependency — so this lives
 * in {@code core} and is shared by both plugin adapters: the Gradle adapter resolves a
 * dependency's POM artifact via Gradle's {@code ArtifactResolutionQuery}, the Maven adapter reads
 * it directly from the local repository, but both hand the resulting file to this same parser.
 *
 * <p>The parser is deliberately minimal — first-level {@code <license><name>} text only, no
 * namespace handling beyond what a stock Maven POM already needs — since more elaborate POM
 * modeling isn't this project's concern (requirements.md Section 12 out of scope: no bundled
 * license-fact database, discovery only).
 *
 * <p>External entity resolution and DOCTYPE declarations are disabled, since this parses XML from
 * dependency artifacts fetched from potentially untrusted repositories, not project-authored
 * content.
 */
public final class PomLicenseParser {

    private PomLicenseParser() {
    }

    /**
     * @return the raw {@code <license><name>} text values found, in document order; empty if the
     * file is missing, unreadable, not valid XML, or declares no licenses.
     */
    public static List<String> parseLicenseNames(Path pomFile) {
        if (pomFile == null || !Files.isRegularFile(pomFile)) {
            return List.of();
        }
        try (InputStream in = Files.newInputStream(pomFile)) {
            return parseLicenseNames(in);
        } catch (Exception e) {
            return List.of();
        }
    }

    static List<String> parseLicenseNames(InputStream pomContent) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);

            DocumentBuilder builder  = factory.newDocumentBuilder();
            Document        document = builder.parse(pomContent);

            List<String> names           = new ArrayList<>();
            NodeList     licenseElements = document.getElementsByTagName("license");
            for (int i = 0; i < licenseElements.getLength(); i++) {
                Element  license      = (Element) licenseElements.item(i);
                NodeList nameElements = license.getElementsByTagName("name");
                if (nameElements.getLength() == 0) {
                    continue;
                }
                String text = nameElements.item(0)
                                          .getTextContent();
                if (text != null && !text.trim()
                                         .isEmpty()) {
                    names.add(text.trim());
                }
            }
            return names;
        } catch (Exception e) {
            return List.of();
        }
    }
}
