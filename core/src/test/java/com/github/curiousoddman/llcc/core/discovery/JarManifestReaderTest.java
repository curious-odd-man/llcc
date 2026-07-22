package com.github.curiousoddman.llcc.core.discovery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.assertj.core.api.Assertions.assertThat;

class JarManifestReaderTest {

    @Test
    void readsMainAttributesFromARealJar(@TempDir Path tempDir) throws IOException {
        Path jarFile = tempDir.resolve("fixture.jar");
        writeJarWithManifest(jarFile, Map.of("Bundle-License", "Apache-2.0", "Implementation-Title", "fixture"));

        Map<String, String> attributes = JarManifestReader.readMainAttributes(jarFile);

        assertThat(attributes).containsEntry("Bundle-License", "Apache-2.0");
        assertThat(attributes).containsEntry("Implementation-Title", "fixture");
    }

    @Test
    void returnsEmptyMapForMissingFile(@TempDir Path tempDir) {
        Path missing = tempDir.resolve("does-not-exist.jar");

        assertThat(JarManifestReader.readMainAttributes(missing)).isEmpty();
    }

    @Test
    void returnsEmptyMapForNullPath() {
        assertThat(JarManifestReader.readMainAttributes(null)).isEmpty();
    }

    @Test
    void returnsEmptyMapForNotAJarFile(@TempDir Path tempDir) throws IOException {
        Path notAJar = tempDir.resolve("not-a-jar.jar");
        Files.writeString(notAJar, "this is not a zip file at all");

        assertThat(JarManifestReader.readMainAttributes(notAJar)).isEmpty();
    }

    private static void writeJarWithManifest(Path jarFile, Map<String, String> attributes) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes()
                .put(Attributes.Name.MANIFEST_VERSION, "1.0");
        attributes.forEach((key, value) -> manifest.getMainAttributes()
                                                   .putValue(key, value));

        try (OutputStream fileOut = Files.newOutputStream(jarFile);
             JarOutputStream jarOut = new JarOutputStream(fileOut, manifest)) {
            // No entries needed beyond the manifest for this test.
        }
    }
}
