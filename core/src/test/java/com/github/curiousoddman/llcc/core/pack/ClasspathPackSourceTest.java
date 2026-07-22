package com.github.curiousoddman.llcc.core.pack;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Exercises {@link ClasspathPackSource} against the fixture packs under
 * {@code core/src/test/resources/pack-sources/sample-packs/} (an id with
 * three semver-shaped versions, {@code widget-a}, and an id with a single
 * plain-integer version, {@code widget-b} — mirroring Knowledge Pack vs
 * Policy Pack version conventions respectively).
 */
class ClasspathPackSourceTest {

    private static final String ROOT = "pack-sources/sample-packs";

    private final ClasspathPackSource source = new ClasspathPackSource(ROOT);

    @Test
    void listsAllFixturePackIdentities() {
        List<PackIdentity> identities = source.list();

        assertThat(identities).containsExactlyInAnyOrder(
                new PackIdentity("widget-a", "1.0.0"),
                new PackIdentity("widget-a", "1.1.0"),
                new PackIdentity("widget-a", "2.0.0"),
                new PackIdentity("widget-b", "1")
        );
    }

    @Test
    void opensAKnownIdentityAndReadsItsContent() throws IOException {
        try (InputStream in = source.open(new PackIdentity("widget-a", "2.0.0"))) {
            String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(content).contains("version: 2.0.0");
        }
    }

    @Test
    void throwsForAnIdentityThatDoesNotExist() {
        assertThatThrownBy(() -> source.open(new PackIdentity("widget-a", "9.9.9")))
                .isInstanceOf(PackSourceException.class)
                .hasMessageContaining("widget-a");
    }

    @Test
    void throwsForAnUnknownId() {
        assertThatThrownBy(() -> source.open(new PackIdentity("nonexistent", "1.0.0")))
                .isInstanceOf(PackSourceException.class);
    }

    @Test
    void normalizesLeadingAndTrailingSlashesInResourceRoot() {
        ClasspathPackSource withSlashes = new ClasspathPackSource("/" + ROOT + "/");

        assertThat(withSlashes.list()).containsExactlyInAnyOrderElementsOf(source.list());
    }

    @Test
    void rejectsBlankResourceRoot() {
        assertThatThrownBy(() -> new ClasspathPackSource("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listReturnsEmptyForAResourceRootThatDoesNotExistAnywhereOnTheClasspath() {
        ClasspathPackSource missing = new ClasspathPackSource("pack-sources/does-not-exist");

        assertThat(missing.list()).isEmpty();
    }

    @Test
    void integratesWithPackVersionResolverForLatestVersion() {
        PackVersionResolver resolver = new PackVersionResolver(source);

        assertThat(resolver.latest("widget-a")).contains(new PackIdentity("widget-a", "2.0.0"));
    }
}
