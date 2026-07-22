package com.github.curiousoddman.llcc.core.pack;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PackVersionResolverTest {

    // --- compareVersions: the "simple semver-ish" scheme ------------------------

    @ParameterizedTest
    @CsvSource({
            "1, 2, -1",
            "2, 1, 1",
            "1, 1, 0",
            "1.0.0, 1.1.0, -1",
            "1.1.0, 2.0.0, -1",
            "2.0.0, 1.1.0, 1",
            "1.0.0, 1.0.0, 0",
            "1.0, 1.0.0, 0",
            "1.2, 1.2.0, 0",
            "1.9.0, 1.10.0, -1",
            "10, 9, 1",
    })
    void comparesVersionsNumericallyPerSegment(String a, String b, int expectedSign) {
        int result = PackVersionResolver.compareVersions(a, b);

        assertThat(Integer.signum(result)).isEqualTo(expectedSign);
    }

    @Test
    void fallsBackToLexicographicComparisonForNonNumericSegments() {
        // Not full semver: no defined pre-release ordering, just string comparison.
        assertThat(PackVersionResolver.compareVersions("1.0.0-alpha", "1.0.0-beta")).isLessThan(0);
        assertThat(Integer.signum(PackVersionResolver.compareVersions("1.0.0-alpha", "1.0.0-alpha"))).isZero();
    }

    // --- latest() against a real PackSource --------------------------------------

    @Test
    void latestPicksTheHighestSemverVersion() {
        PackSource source = fixedSource(
                new PackIdentity("widget-a", "1.0.0"),
                new PackIdentity("widget-a", "1.1.0"),
                new PackIdentity("widget-a", "2.0.0")
        );

        Optional<PackIdentity> latest = new PackVersionResolver(source).latest("widget-a");

        assertThat(latest).contains(new PackIdentity("widget-a", "2.0.0"));
    }

    @Test
    void latestPicksTheHighestPlainIntegerVersion() {
        PackSource source = fixedSource(
                new PackIdentity("widget-b", "1"),
                new PackIdentity("widget-b", "2"),
                new PackIdentity("widget-b", "10")
        );

        Optional<PackIdentity> latest = new PackVersionResolver(source).latest("widget-b");

        assertThat(latest).contains(new PackIdentity("widget-b", "10"));
    }

    @Test
    void latestReturnsEmptyForUnknownId() {
        PackSource source = fixedSource(new PackIdentity("widget-a", "1.0.0"));

        assertThat(new PackVersionResolver(source).latest("nonexistent")).isEmpty();
    }

    @Test
    void latestIgnoresOtherIdsWhenMultipleArePresent() {
        PackSource source = fixedSource(
                new PackIdentity("widget-a", "9.0.0"),
                new PackIdentity("widget-b", "1"),
                new PackIdentity("widget-b", "2")
        );

        assertThat(new PackVersionResolver(source).latest("widget-b"))
                .contains(new PackIdentity("widget-b", "2"));
    }

    private static PackSource fixedSource(PackIdentity... identities) {
        List<PackIdentity> list = List.of(identities);
        return new PackSource() {
            @Override
            public List<PackIdentity> list() {
                return list;
            }

            @Override
            public java.io.InputStream open(PackIdentity id) {
                throw new UnsupportedOperationException("not needed for this test");
            }
        };
    }
}
