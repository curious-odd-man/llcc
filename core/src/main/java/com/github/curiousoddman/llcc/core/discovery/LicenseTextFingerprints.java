package com.github.curiousoddman.llcc.core.discovery;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A small, hardcoded set of substring fingerprints for well-known open
 * source license texts (prompt1.md §7: "a small hardcoded set for v1
 * rather than a full Knowledge Pack").
 *
 * <p>Each entry requires <em>all</em> of its marker phrases to be present
 * (case-insensitively) before it matches, to avoid false positives from a
 * single common word. Checked in declaration order; the first full match
 * wins, so more specific entries (e.g. a particular GPL version) are listed
 * ahead of anything that could be a partial substring of another.
 *
 * <p>This is intentionally narrow — it recognizes exact, unmodified license
 * text for the license identifiers explicitly used as examples throughout
 * requirements.md, not a general-purpose license classifier. A dependency
 * bundling a license this table doesn't recognize simply isn't matched by
 * this discovery step, and falls through to {@code unknown} handling
 * upstream — which is the correct, honest behavior rather than guessing.
 */
final class LicenseTextFingerprints {

    private static final List<Fingerprint> FINGERPRINTS = Arrays.asList(
            new Fingerprint("Apache-2.0", "Apache License", "Version 2.0"),
            new Fingerprint("MIT", "Permission is hereby granted, free of charge"),
            new Fingerprint("ISC", "Permission to use, copy, modify, and/or distribute this software"),
            new Fingerprint("BSD-3-Clause",
                    "Redistribution and use in source and binary forms",
                    "may be used to endorse or promote products derived from this software"),
            new Fingerprint("BSD-2-Clause", "Redistribution and use in source and binary forms"),
            new Fingerprint("GPL-3.0-only", "GNU GENERAL PUBLIC LICENSE", "Version 3"),
            new Fingerprint("GPL-2.0-only", "GNU GENERAL PUBLIC LICENSE", "Version 2"),
            new Fingerprint("LGPL-3.0-only", "GNU LESSER GENERAL PUBLIC LICENSE", "Version 3"),
            new Fingerprint("LGPL-2.1-only", "GNU LESSER GENERAL PUBLIC LICENSE", "Version 2.1"),
            new Fingerprint("EPL-2.0", "Eclipse Public License", "Version 2.0"),
            new Fingerprint("EPL-1.0", "Eclipse Public License", "Version 1.0"),
            new Fingerprint("MPL-2.0", "Mozilla Public License", "Version 2.0")
    );

    private LicenseTextFingerprints() {
    }

    /**
     * @return the SPDX identifier of the first fingerprint whose markers
     * all appear (case-insensitively) in {@code text}, if any.
     */
    static Optional<String> match(String text) {
        if (text == null || text.isEmpty()) {
            return Optional.empty();
        }
        String haystack = text.toLowerCase(Locale.ROOT);
        for (Fingerprint fingerprint : FINGERPRINTS) {
            if (fingerprint.matches(haystack)) {
                return Optional.of(fingerprint.identifier);
            }
        }
        return Optional.empty();
    }

    private static final class Fingerprint {

        private final String       identifier;
        private final List<String> markers;

        private Fingerprint(String identifier, String... markers) {
            this.identifier = identifier;
            this.markers = Arrays.asList(markers);
        }

        private boolean matches(String lowerCaseHaystack) {
            for (String marker : markers) {
                if (!lowerCaseHaystack.contains(marker.toLowerCase(Locale.ROOT))) {
                    return false;
                }
            }
            return true;
        }
    }
}
