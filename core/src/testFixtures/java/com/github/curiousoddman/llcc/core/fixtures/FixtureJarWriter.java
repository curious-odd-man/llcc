package com.github.curiousoddman.llcc.core.fixtures;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * Materializes one {@link FixtureDependency} as a real jar file on disk (steps.md Phase 12
 * "Fixture jars"): its {@code META-INF/MANIFEST.MF} main attributes, plus a bundled {@code LICENSE}
 * entry when the fixture has one.
 *
 * <p>Plain {@code java.util.jar} — no Gradle/Maven API — so this can be used directly by Maven
 * integration tests (which just need a {@code File} to point an {@code Artifact} at) as well as
 * indirectly by Gradle TestKit tests via {@link FixtureRepositoryBuilder}.
 */
public final class FixtureJarWriter {

    private FixtureJarWriter() {
    }

    public static void write(FixtureDependency fixture, Path jarFile) throws IOException {
        Objects.requireNonNull(fixture, "fixture must not be null");
        Objects.requireNonNull(jarFile, "jarFile must not be null");

        Manifest manifest = new Manifest();
        manifest.getMainAttributes()
                .put(Attributes.Name.MANIFEST_VERSION, "1.0");
        for (Map.Entry<String, String> attribute : fixture.getManifestAttributes()
                                                          .entrySet()) {
            manifest.getMainAttributes()
                    .putValue(attribute.getKey(), attribute.getValue());
        }

        if (jarFile.getParent() != null) {
            Files.createDirectories(jarFile.getParent());
        }

        try (OutputStream fileOut = Files.newOutputStream(jarFile);
             JarOutputStream jarOut = new JarOutputStream(fileOut, manifest)) {
            writeEntry(jarOut, "fixture-marker.txt", fixture.getCoordinates()
                                                            .toGav() + "\n");

            Optional<String> licenseFileText = fixture.getLicenseFileText();
            if (licenseFileText.isPresent()) {
                writeEntry(jarOut, "LICENSE", licenseFileText.get());
            }
        }
    }

    private static void writeEntry(JarOutputStream jarOut, String name, String content) throws IOException {
        jarOut.putNextEntry(new JarEntry(name));
        jarOut.write(content.getBytes(StandardCharsets.UTF_8));
        jarOut.closeEntry();
    }
}
