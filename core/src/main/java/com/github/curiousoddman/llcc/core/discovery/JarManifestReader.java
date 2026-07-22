package com.github.curiousoddman.llcc.core.discovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Reads a resolved dependency's {@code META-INF/MANIFEST.MF} main attributes into the plain
 * {@code Map<String, String>} shape {@link LicenseDiscoveryContext#getManifestAttributes()}
 * expects (steps.md Phase 11: populating a real {@link LicenseDiscoveryContext} from an actual
 * resolved artifact).
 *
 * <p>Pure {@code java.util.jar} — no Gradle/Maven API — so it lives in {@code core} and is shared
 * by both plugin adapters' context-building code, rather than being written twice.
 *
 * <p>Silently returns an empty map on any failure (missing file, unreadable jar, no manifest)
 * rather than throwing: a jar this doesn't like shouldn't break the whole build, matching the
 * "silently finds nothing" philosophy of {@link JarManifestDiscoverySource} and
 * {@link LicenseFileDiscoverySource}.
 */
public final class JarManifestReader {

    private JarManifestReader() {
    }

    public static Map<String, String> readMainAttributes(Path jarFile) {
        if (jarFile == null || !Files.isRegularFile(jarFile)) {
            return Map.of();
        }
        try (JarFile jar = new JarFile(jarFile.toFile())) {
            Manifest manifest = jar.getManifest();
            if (manifest == null) {
                return Map.of();
            }
            Map<String, String> attributes = new LinkedHashMap<>();
            manifest.getMainAttributes()
                    .forEach((key, value) ->
                            attributes.put(String.valueOf(key), String.valueOf(value)));
            return attributes;
        } catch (IOException | RuntimeException e) {
            return Map.of();
        }
    }
}
