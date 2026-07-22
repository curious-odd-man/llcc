package com.github.curiousoddman.llcc.core.fixtures;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Materializes one {@link FixtureDependency} as a real, minimal Maven POM file on disk (steps.md
 * Phase 12 "Fixture jars"): just enough structure — {@code groupId}/{@code artifactId}/
 * {@code version} and a {@code <licenses>} block when the fixture declares one — for
 * {@code core.discovery.PomLicenseParser} and {@code SpdxMetadataDiscoverySource}/
 * {@code MavenPomDiscoverySource} to read.
 */
public final class FixturePomWriter {

    private FixturePomWriter() {
    }

    public static void write(FixtureDependency fixture, Path pomFile) throws IOException {
        Objects.requireNonNull(fixture, "fixture must not be null");
        Objects.requireNonNull(pomFile, "pomFile must not be null");

        if (pomFile.getParent() != null) {
            Files.createDirectories(pomFile.getParent());
        }
        Files.writeString(pomFile, toXml(fixture));
    }

    private static String toXml(FixtureDependency fixture) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\">\n");
        xml.append("  <modelVersion>4.0.0</modelVersion>\n");
        xml.append("  <groupId>")
           .append(fixture.getCoordinates()
                          .getGroupId())
           .append("</groupId>\n");
        xml.append("  <artifactId>")
           .append(fixture.getCoordinates()
                          .getArtifactId())
           .append("</artifactId>\n");
        xml.append("  <version>")
           .append(fixture.getCoordinates()
                          .getVersion())
           .append("</version>\n");
        xml.append("  <packaging>jar</packaging>\n");

        if (!fixture.getPomLicenseNames()
                    .isEmpty()) {
            xml.append("  <licenses>\n");
            for (String name : fixture.getPomLicenseNames()) {
                xml.append("    <license>\n");
                xml.append("      <name>")
                   .append(escapeXml(name))
                   .append("</name>\n");
                xml.append("    </license>\n");
            }
            xml.append("  </licenses>\n");
        }

        xml.append("</project>\n");
        return xml.toString();
    }

    private static String escapeXml(String value) {
        return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;");
    }
}
