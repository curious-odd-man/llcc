package com.github.curiousoddman.llcc.core.fixtures;

import com.github.curiousoddman.llcc.core.evaluation.EvaluationStatus;

import java.util.List;
import java.util.Map;

/**
 * The shared fixture dependency roster (steps.md Phase 12), reused by {@code core}'s own
 * fixture-consistency test, the Gradle TestKit functional tests, and the Maven
 * {@code maven-plugin-testing-harness} integration tests (steps.md Phase 13) — one roster, so a
 * fixture behaving differently across build tools is a real cross-tool parity bug, not a
 * difference in test data.
 *
 * <p>Covers every discovery source and policy outcome called out in prompt1.md Section 10's
 * shared-fixtures list ("POM license blocks, manifest entries, LICENSE files, SPDX conflicts,
 * unknown licenses"), plus overrides, aliases, and dual-licensing, evaluated against
 * {@link FixturePolicy}.
 */
public final class FixtureDependencies {

    /**
     * Apache-2.0, declared as a syntactically-valid-SPDX POM {@code <license><name>} — resolved by
     * {@code SpdxMetadataDiscoverySource} (discovery priority 2). Allowed by {@link FixturePolicy}.
     */
    public static final FixtureDependency APACHE_VIA_POM = FixtureDependency.builder(
                                                                                    "org.fixtures", "apache-pom-lib", "1.0.0",
                                                                                    "Apache-2.0 declared via a POM license block that is already valid SPDX")
                                                                            .pomLicenseNames(List.of("Apache-2.0"))
                                                                            .expectedLicenseIdentifier("Apache-2.0")
                                                                            .expectedStatus(EvaluationStatus.PASS)
                                                                            .build();

    /**
     * MIT, declared only via the jar manifest's {@code Bundle-License} header — resolved by
     * {@code JarManifestDiscoverySource} (discovery priority 5), since there's no POM/Gradle
     * metadata signal at all for this fixture. Allowed by {@link FixturePolicy}.
     */
    public static final FixtureDependency MIT_VIA_MANIFEST = FixtureDependency.builder(
                                                                                      "org.fixtures", "mit-manifest-lib", "1.0.0",
                                                                                      "MIT declared only via the jar's Bundle-License manifest header")
                                                                              .manifestAttributes(Map.of("Bundle-License", "MIT"))
                                                                              .expectedLicenseIdentifier("MIT")
                                                                              .expectedStatus(EvaluationStatus.PASS)
                                                                              .build();

    /**
     * GPL-3.0-only, identifiable only by fingerprinting the bundled {@code LICENSE} file's text —
     * resolved by {@code LicenseFileDiscoverySource} (discovery priority 6), the last resort.
     * Denied by {@link FixturePolicy}.
     */
    public static final FixtureDependency GPL_VIA_LICENSE_FILE = FixtureDependency.builder(
                                                                                          "org.fixtures", "gpl-license-file-lib", "1.0.0",
                                                                                          "GPL-3.0-only identifiable only by scanning the bundled LICENSE file text")
                                                                                  .licenseFileText(
                                                                                          "GNU GENERAL PUBLIC LICENSE\n"
                                                                                                  + "Version 3, 29 June 2007\n\n"
                                                                                                  + "Copyright (C) 2007 Free Software Foundation, Inc. <https://fsf.org/>\n"
                                                                                                  + "Everyone is permitted to copy and distribute verbatim copies of this "
                                                                                                  + "license document, but changing it is not allowed.\n")
                                                                                  .expectedLicenseIdentifier("GPL-3.0-only")
                                                                                  .expectedStatus(EvaluationStatus.FAIL)
                                                                                  .build();

    /**
     * No POM license, no manifest header, no bundled license file — nothing for any discovery
     * source to find at all. {@link FixturePolicy} declares {@code unknown: unknown}, so this
     * stays {@link EvaluationStatus#UNKNOWN} rather than failing the build on its own.
     */
    public static final FixtureDependency UNKNOWN_LIB = FixtureDependency.builder(
                                                                                 "org.fixtures", "unknown-lib", "1.0.0",
                                                                                 "No license signal anywhere: no POM license, manifest header, or bundled file")
                                                                         .expectedStatus(EvaluationStatus.UNKNOWN)
                                                                         .build();

    /**
     * Disagreeing signals: POM says Apache-2.0 (valid SPDX, discovery priority 2), manifest says
     * GPL-3.0-only (priority 5). Discovery should report this as conflicting, but since priority 2
     * outranks priority 5, evaluation still proceeds against the higher-priority Apache-2.0 and
     * passes (requirements.md Section 6.2 "If multiple sources disagree, the plugin shall report
     * the conflict" — reporting the disagreement doesn't mean refusing to pick a winner).
     */
    public static final FixtureDependency CONFLICTING_LIB = FixtureDependency.builder(
                                                                                     "org.fixtures", "conflicting-lib", "1.0.0",
                                                                                     "POM (Apache-2.0) and manifest (GPL-3.0-only) disagree; POM's higher priority wins")
                                                                             .pomLicenseNames(List.of("Apache-2.0"))
                                                                             .manifestAttributes(Map.of("Bundle-License", "GPL-3.0-only"))
                                                                             .expectedLicenseIdentifier("Apache-2.0")
                                                                             .expectedStatus(EvaluationStatus.PASS)
                                                                             .expectedConflicting(true)
                                                                             .build();

    /**
     * Dual-licensed under the POM's own multiple {@code <license>} entries, joined with
     * {@code " OR "} into the single compound SPDX expression {@code "MIT OR Apache-2.0"}
     * (requirements.md Section 6.3 "multiple licenses"). {@link FixturePolicy} allows that exact
     * compound string, demonstrating that policy matching needs the precise compound expression —
     * it isn't decomposed into its component licenses (see {@code core.evaluation.PolicyEvaluator}
     * javadoc).
     */
    public static final FixtureDependency DUAL_LICENSED_LIB = FixtureDependency.builder(
                                                                                       "org.fixtures", "dual-licensed-lib", "1.0.0",
                                                                                       "Dual-licensed POM (MIT, Apache-2.0), joined into one compound SPDX expression")
                                                                               .pomLicenseNames(List.of("MIT", "Apache-2.0"))
                                                                               .expectedLicenseIdentifier("MIT OR Apache-2.0")
                                                                               .expectedStatus(EvaluationStatus.PASS)
                                                                               .build();

    /**
     * POM license text that is free-text, not valid SPDX on its own ({@code MavenPomDiscoverySource},
     * priority 3, not the priority-2 SPDX step), but resolves via {@link FixturePolicy}'s
     * {@code aliases:} table (requirements-policy-packs.md Section 8).
     */
    public static final FixtureDependency ALIAS_LIB = FixtureDependency.builder(
                                                                               "org.fixtures", "alias-lib", "1.0.0",
                                                                               "Free-text POM license name (\"Apache License 2.0\") resolved via a policy alias")
                                                                       .pomLicenseNames(List.of("Apache License 2.0"))
                                                                       .expectedLicenseIdentifier("Apache-2.0")
                                                                       .expectedStatus(EvaluationStatus.PASS)
                                                                       .build();

    /**
     * Manifest says GPL-3.0-only — that's what raw discovery resolves to, since
     * {@code core.discovery.DefaultLicenseDiscoveryEngine} deliberately never applies overrides
     * (see its javadoc). {@link FixturePolicy} declares a manual override for this exact
     * {@code group:artifact} forcing Apache-2.0 instead — applied later, during evaluation, where
     * overrides always win regardless of what discovery found (requirements.md Section 6.6).
     */
    public static final FixtureDependency OVERRIDE_LIB = FixtureDependency.builder(
                                                                                  "org.fixtures", "override-lib", "1.0.0",
                                                                                  "Manifest says GPL-3.0-only, but a policy override forces Apache-2.0 at evaluation time")
                                                                          .manifestAttributes(Map.of("Bundle-License", "GPL-3.0-only"))
                                                                          .expectedLicenseIdentifier("GPL-3.0-only")
                                                                          .expectedStatus(EvaluationStatus.PASS)
                                                                          .build();

    /**
     * MPL-2.0, valid SPDX via the POM — {@link FixturePolicy} lists it under {@code warn:}, so
     * this fixture exercises the {@link EvaluationStatus#WARNING} outcome rather than PASS/FAIL.
     */
    public static final FixtureDependency WARN_LIB = FixtureDependency.builder(
                                                                              "org.fixtures", "warn-lib", "1.0.0",
                                                                              "MPL-2.0 via POM, flagged by FixturePolicy's warn list rather than allow/deny")
                                                                      .pomLicenseNames(List.of("MPL-2.0"))
                                                                      .expectedLicenseIdentifier("MPL-2.0")
                                                                      .expectedStatus(EvaluationStatus.WARNING)
                                                                      .build();

    /**
     * Every fixture above, in a stable, deterministic order (declaration order) — the roster
     * {@link FixtureRepositoryBuilder} materializes in full and {@code FixtureRosterTest} verifies
     * end to end.
     */
    public static final List<FixtureDependency> ALL = List.of(
            APACHE_VIA_POM,
            MIT_VIA_MANIFEST,
            GPL_VIA_LICENSE_FILE,
            UNKNOWN_LIB,
            CONFLICTING_LIB,
            DUAL_LICENSED_LIB,
            ALIAS_LIB,
            OVERRIDE_LIB,
            WARN_LIB
    );

    private FixtureDependencies() {
    }
}
