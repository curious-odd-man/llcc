package com.github.curiousoddman.llcc.core.fixtures;

import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.YamlPolicyLoader;

/**
 * The single {@code licenses.yml} content every {@link FixtureDependency}'s
 * {@code expectedStatus}/{@code expectedLicenseIdentifier} in {@link FixtureDependencies} is
 * defined against (steps.md Phase 12 "Shared golden outputs").
 *
 * <p>Both Phase 13 test suites (Gradle TestKit, Maven integration harness) write {@link #YAML} to
 * disk as their fixture project's policy file, so the exact same policy — not just the exact same
 * dependency set — is exercised in both build tools.
 */
public final class FixturePolicy {

    /**
     * Matches every {@link FixtureDependency} constant in {@link FixtureDependencies}:
     * <ul>
     *     <li>{@code allow}: Apache-2.0, MIT, and the exact compound expression
     *     {@code "MIT OR Apache-2.0"} (demonstrating compound expressions need an exact policy
     *     match, per {@code core.evaluation.PolicyEvaluator})</li>
     *     <li>{@code deny}: GPL-3.0-only</li>
     *     <li>{@code warn}: MPL-2.0</li>
     *     <li>{@code unknown}: {@code unknown} (neither pass nor fail on its own)</li>
     *     <li>an {@code override} forcing {@code org.fixtures:override-lib} to Apache-2.0</li>
     *     <li>an {@code alias} resolving the free-text POM name {@code "Apache License 2.0"} to
     *     {@code Apache-2.0}</li>
     * </ul>
     */
    public static final String YAML = ""
            + "allow:\n"
            + "  - Apache-2.0\n"
            + "  - MIT\n"
            + "  - MIT OR Apache-2.0\n"
            + "\n"
            + "deny:\n"
            + "  - GPL-3.0-only\n"
            + "\n"
            + "warn:\n"
            + "  - MPL-2.0\n"
            + "\n"
            + "unknown: unknown\n"
            + "\n"
            + "overrides:\n"
            + "  org.fixtures:override-lib:\n"
            + "    license: Apache-2.0\n"
            + "\n"
            + "aliases:\n"
            + "  Apache License 2.0: Apache-2.0\n";

    private FixturePolicy() {
    }

    /**
     * Parses {@link #YAML} via the real {@link YamlPolicyLoader}, for callers (like
     * {@code core}'s own {@code FixtureRosterTest}) that want the parsed {@link Policy} directly
     * rather than writing {@link #YAML} to a file first.
     */
    public static Policy asPolicy() {
        return new YamlPolicyLoader().loadFromString(YAML, "<fixture policy>");
    }
}
