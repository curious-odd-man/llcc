package com.github.curiousoddman.llc.core.pack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilesystemPackSourceTest {

    private static void writePack(Path root, String id, String version, String content) throws IOException {
        Path dir = root.resolve(id);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(version + ".yml"), content);
    }

    @Test
    void listsPacksLaidOutOnDisk(@TempDir Path root) throws IOException {
        writePack(root, "acme-corp", "1.0.0", "id: acme-corp\nversion: 1.0.0\n");
        writePack(root, "acme-corp", "1.1.0", "id: acme-corp\nversion: 1.1.0\n");
        writePack(root, "other-org", "1", "id: other-org\nversion: 1\n");

        FilesystemPackSource source = new FilesystemPackSource(root);

        assertThat(source.list()).containsExactlyInAnyOrder(
                new PackIdentity("acme-corp", "1.0.0"),
                new PackIdentity("acme-corp", "1.1.0"),
                new PackIdentity("other-org", "1")
        );
    }

    @Test
    void opensAKnownIdentityAndReadsItsContent(@TempDir Path root) throws IOException {
        writePack(root, "acme-corp", "1.0.0", "id: acme-corp\nversion: 1.0.0\n");
        FilesystemPackSource source = new FilesystemPackSource(root);

        try (InputStream in = source.open(new PackIdentity("acme-corp", "1.0.0"))) {
            String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(content).contains("version: 1.0.0");
        }
    }

    @Test
    void throwsForAMissingFile(@TempDir Path root) throws IOException {
        writePack(root, "acme-corp", "1.0.0", "id: acme-corp\nversion: 1.0.0\n");
        FilesystemPackSource source = new FilesystemPackSource(root);

        assertThatThrownBy(() -> source.open(new PackIdentity("acme-corp", "9.9.9")))
                .isInstanceOf(PackSourceException.class);
    }

    @Test
    void listReturnsEmptyForANonExistentRoot(@TempDir Path root) {
        FilesystemPackSource source = new FilesystemPackSource(root.resolve("does-not-exist"));

        assertThat(source.list()).isEmpty();
    }

    @Test
    void ignoresNonYamlFilesInAnIdDirectory(@TempDir Path root) throws IOException {
        Path dir = root.resolve("acme-corp");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("1.0.0.yml"), "id: acme-corp\nversion: 1.0.0\n");
        Files.writeString(dir.resolve("README.md"), "not a pack");

        FilesystemPackSource source = new FilesystemPackSource(root);

        assertThat(source.list()).containsExactly(new PackIdentity("acme-corp", "1.0.0"));
    }

    @Test
    void integratesWithPackVersionResolverForLatestVersion(@TempDir Path root) throws IOException {
        writePack(root, "acme-corp", "1.0.0", "v1");
        writePack(root, "acme-corp", "2.0.0", "v2");
        FilesystemPackSource source = new FilesystemPackSource(root);

        PackVersionResolver resolver = new PackVersionResolver(source);
        assertThat(resolver.latest("acme-corp")).contains(new PackIdentity("acme-corp", "2.0.0"));

        try (InputStream in = resolver.openLatest("acme-corp")) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("v2");
        }
    }

    @Test
    void openLatestThrowsWhenNoPackExistsForId(@TempDir Path root) {
        FilesystemPackSource source = new FilesystemPackSource(root);
        PackVersionResolver resolver = new PackVersionResolver(source);

        assertThatThrownBy(() -> resolver.openLatest("nonexistent"))
                .isInstanceOf(PackSourceException.class);
    }

    @Test
    void listOnAFileRatherThanADirectoryReturnsEmptyRatherThanThrowing(@TempDir Path root) throws IOException {
        Path notADirectory = root.resolve("actually-a-file");
        Files.writeString(notADirectory, "oops");

        FilesystemPackSource source = new FilesystemPackSource(notADirectory);

        assertThat(source.list()).isEmpty();
    }
}
