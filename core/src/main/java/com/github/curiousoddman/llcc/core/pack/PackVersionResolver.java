package com.github.curiousoddman.llcc.core.pack;

import java.io.InputStream;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

/**
 * Resolves "the latest version of pack X" against a {@link PackSource},
 * for callers that reference a pack by id alone (requirements-policy-packs.md
 * §3 "Versioned": {@code license-policies} with versions {@code 1.0.0},
 * {@code 1.1.0}, {@code 2.0.0} — "this allows policy updates without
 * requiring plugin updates").
 *
 * <p><b>Deliberately simple.</b> {@link #compareVersions} splits each
 * version string on {@code .} and compares segment-by-segment, numerically
 * where a segment parses as an integer and lexicographically otherwise; a
 * missing trailing segment is treated as {@code 0}. This correctly orders
 * both the plain-integer versions Policy Packs use ({@code "1"}, {@code "2"})
 * and the semver-shaped versions Knowledge Packs use ({@code "1.0.0"},
 * {@code "1.1.0"}, {@code "2.0.0"}) for the common case of released,
 * numeric-only versions. It is <b>not</b> a full semver implementation:
 * there's no pre-release ({@code -rc.1}) or build-metadata ({@code +build.5})
 * precedence handling, and non-numeric segments fall back to plain string
 * comparison rather than any semver-defined rule. Full semver range
 * resolution (e.g. {@code ^1.2.0}) is out of scope for this phase.
 */
public final class PackVersionResolver {

    private final PackSource source;

    public PackVersionResolver(PackSource source) {
        this.source = source;
    }

    /**
     * The highest-versioned {@link PackIdentity} registered for {@code id}
     * in the underlying {@link PackSource}, per {@link #compareVersions}.
     */
    public Optional<PackIdentity> latest(String id) {
        return source.list()
                     .stream()
                     .filter(identity -> identity.getId()
                                                 .equals(id))
                     .max(Comparator.comparing(PackIdentity::getVersion, PackVersionResolver::compareVersions));
    }

    /**
     * Opens the latest version of pack {@code id}.
     *
     * @throws PackSourceException if no pack with this id is available
     */
    public InputStream openLatest(String id) {
        PackIdentity identity = latest(id).orElseThrow(
                () -> new PackSourceException("No pack found for id '" + id + "'"));
        return source.open(identity);
    }

    /**
     * Compares two version strings using the simple, segment-by-segment
     * scheme documented on this class. Exposed as a standalone utility
     * since it's independently useful (and independently testable) beyond
     * just {@link #latest}.
     */
    public static int compareVersions(String a, String b) {
        String[] partsA = a.split("\\.", -1);
        String[] partsB = b.split("\\.", -1);
        int      length = Math.max(partsA.length, partsB.length);
        for (int i = 0; i < length; i++) {
            String  segmentA = i < partsA.length ? partsA[i] : "0";
            String  segmentB = i < partsB.length ? partsB[i] : "0";
            Integer numericA = tryParseInt(segmentA);
            Integer numericB = tryParseInt(segmentB);
            int     comparison;
            if (numericA != null && numericB != null) {
                comparison = Integer.compare(numericA, numericB);
            } else {
                comparison = segmentA.toLowerCase(Locale.ROOT)
                                     .compareTo(segmentB.toLowerCase(Locale.ROOT));
            }
            if (comparison != 0) {
                return comparison;
            }
        }
        return 0;
    }

    private static Integer tryParseInt(String segment) {
        try {
            return Integer.valueOf(segment);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
