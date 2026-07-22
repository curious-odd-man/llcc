package com.github.curiousoddman.llcc.core.license;

/**
 * Where a {@link License} was detected from, in the priority order defined
 * by requirements.md Section 6.2 / prompt1.md Section 7. Lower {@link #ordinal()}
 * wins when sources disagree, since {@code values()} is declared in
 * descending priority order.
 *
 * <p>Populated by the Phase 8 license discovery chain. {@code EXTERNAL_PROVIDER}
 * is defined here as the extension point named in requirements.md Section 6.2
 * item 7, but v1 ships no implementation that produces it (prompt1.md Section 7).
 */
public enum LicenseSource {

    MANUAL_OVERRIDE,
    SPDX_METADATA,
    MAVEN_POM,
    GRADLE_METADATA,
    JAR_MANIFEST,
    LICENSE_FILE_SCAN,
    EXTERNAL_PROVIDER
}
