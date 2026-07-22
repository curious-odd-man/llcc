package com.github.curiousoddman.llcc.core.discovery;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.license.LicenseSource;
import com.github.curiousoddman.llcc.core.policy.Policy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class LicenseFileDiscoverySourceTest {

    private final LicenseFileDiscoverySource source      = new LicenseFileDiscoverySource();
    private final Policy                     emptyPolicy = Policy.builder()
                                                                 .build();

    private static Dependency dep() {
        return Dependency.builder(new DependencyCoordinates("com.example", "lib", "1.0"), DependencyScope.COMPILE)
                         .build();
    }

    private static Path buildJar(Path dir, String entryName, String content) throws IOException {
        Path jarPath = dir.resolve("lib-1.0.jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(jarPath))) {
            if (entryName != null) {
                jar.putNextEntry(new JarEntry(entryName));
                if (content != null) {
                    jar.write(content.getBytes(StandardCharsets.UTF_8));
                }
                jar.closeEntry();
            }
        }
        return jarPath;
    }

    @Test
    void sourceTypeIsLicenseFileScan() {
        assertThat(source.getSourceType()).isEqualTo(LicenseSource.LICENSE_FILE_SCAN);
    }

    @Test
    void findsAndMatchesRootLevelLicenseFile(@TempDir Path tempDir) throws IOException {
        Path                    jar     = buildJar(tempDir, "LICENSE", "Apache License Version 2.0, January 2004 http://www.apache.org/licenses/");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(jar)
                                                                 .build();

        Optional<License> result = source.discover(context, emptyPolicy);

        assertThat(result).isPresent();
        assertThat(result.get()
                         .getIdentifier()).isEqualTo("Apache-2.0");
        assertThat(result.get()
                         .getSource()).isEqualTo(LicenseSource.LICENSE_FILE_SCAN);
    }

    @Test
    void findsLicenseFileNestedUnderMetaInf(@TempDir Path tempDir) throws IOException {
        Path                    jar     = buildJar(tempDir, "META-INF/LICENSE.txt", "Permission is hereby granted, free of charge, to any person...");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(jar)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("MIT"));
    }

    @Test
    void matchesCopyingFileName(@TempDir Path tempDir) throws IOException {
        Path                    jar     = buildJar(tempDir, "COPYING", "GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(jar)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).hasValueSatisfying(
                license -> assertThat(license.getIdentifier()).isEqualTo("GPL-3.0-only"));
    }

    @Test
    void jarWithNoLicenseEntryYieldsEmpty(@TempDir Path tempDir) throws IOException {
        Path                    jar     = buildJar(tempDir, "some/other/File.class", "not a license");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(jar)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void licenseFileWithUnrecognizedTextYieldsEmpty(@TempDir Path tempDir) throws IOException {
        Path                    jar     = buildJar(tempDir, "LICENSE", "Some totally custom license text nobody recognizes.");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(jar)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void noArtifactFileYieldsEmpty() {
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void corruptOrMissingFileYieldsEmptyRatherThanThrowing(@TempDir Path tempDir) throws IOException {
        Path notAJar = tempDir.resolve("not-a-jar.jar");
        try (OutputStream out = Files.newOutputStream(notAJar)) {
            out.write("this is not a zip file".getBytes(StandardCharsets.UTF_8));
        }
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(notAJar)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }

    @Test
    void nonExistentFileYieldsEmptyRatherThanThrowing(@TempDir Path tempDir) {
        Path                    missing = tempDir.resolve("does-not-exist.jar");
        LicenseDiscoveryContext context = LicenseDiscoveryContext.builder(dep())
                                                                 .artifactFile(missing)
                                                                 .build();

        assertThat(source.discover(context, emptyPolicy)).isEmpty();
    }
}
