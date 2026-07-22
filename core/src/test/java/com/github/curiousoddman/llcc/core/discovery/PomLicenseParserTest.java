package com.github.curiousoddman.llcc.core.discovery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PomLicenseParserTest {

    @Test
    void parsesSingleLicenseName(@TempDir Path tempDir) throws IOException {
        Path pom = writePom(tempDir, "<project>"
                + "<licenses><license><name>Apache-2.0</name></license></licenses>"
                + "</project>");

        assertThat(PomLicenseParser.parseLicenseNames(pom)).containsExactly("Apache-2.0");
    }

    @Test
    void parsesMultipleLicensesForDualLicensedPom(@TempDir Path tempDir) throws IOException {
        Path pom = writePom(tempDir, "<project><licenses>"
                + "<license><name>MIT</name></license>"
                + "<license><name>Apache-2.0</name></license>"
                + "</licenses></project>");

        assertThat(PomLicenseParser.parseLicenseNames(pom)).containsExactly("MIT", "Apache-2.0");
    }

    @Test
    void returnsEmptyForPomWithNoLicenses(@TempDir Path tempDir) throws IOException {
        Path pom = writePom(tempDir, "<project><groupId>org.foo</groupId></project>");

        assertThat(PomLicenseParser.parseLicenseNames(pom)).isEmpty();
    }

    @Test
    void returnsEmptyForMissingFile(@TempDir Path tempDir) {
        Path missing = tempDir.resolve("does-not-exist.pom");

        assertThat(PomLicenseParser.parseLicenseNames(missing)).isEmpty();
    }

    @Test
    void returnsEmptyForNullPath() {
        assertThat(PomLicenseParser.parseLicenseNames((Path) null)).isEmpty();
    }

    @Test
    void returnsEmptyForMalformedXml(@TempDir Path tempDir) throws IOException {
        Path pom = writePom(tempDir, "<project><licenses><license><name>Apache-2.0</name>");

        assertThat(PomLicenseParser.parseLicenseNames(pom)).isEmpty();
    }

    @Test
    void ignoresLicenseElementsWithNoNameChild() {
        List<String> names = PomLicenseParser.parseLicenseNames(
                new ByteArrayInputStream(
                        "<project><licenses><license><url>https://example.org</url></license></licenses></project>"
                                .getBytes(StandardCharsets.UTF_8)));

        assertThat(names).isEmpty();
    }

    private static Path writePom(Path tempDir, String xml) throws IOException {
        Path pom = tempDir.resolve("fixture.pom");
        Files.writeString(pom, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" + xml);
        return pom;
    }
}
