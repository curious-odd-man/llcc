package com.github.curiousoddman.llcc.core.config;

import java.util.Objects;
import java.util.Optional;

/**
 * A single entry of the {@code overrides:} config block, keyed by
 * {@code group:artifact} (requirements.md Section 6.6):
 *
 * <pre>{@code
 * overrides:
 *   org.foo:legacy-lib:
 *     license: Apache-2.0
 *   org.bar:broken-lib:
 *     ignore: true
 * }</pre>
 *
 * <p>Overrides always win over discovered license data and are always shown
 * in reports (requirements.md Section 6.6). Parsed by the Phase 3 policy
 * YAML loader; applied by the Phase 4 evaluation engine as step 2 of the
 * per-dependency evaluation order (prompt1.md Section 6).
 */
public final class OverrideConfig {

    private final String  license;
    private final boolean ignore;

    public OverrideConfig(String license, boolean ignore) {
        this.license = license;
        this.ignore = ignore;
    }

    public static OverrideConfig license(String license) {
        return new OverrideConfig(Objects.requireNonNull(license, "license must not be null"), false);
    }

    public static OverrideConfig ignore() {
        return new OverrideConfig(null, true);
    }

    /**
     * The license identifier to force for this dependency, if set.
     */
    public Optional<String> getLicense() {
        return Optional.ofNullable(license);
    }

    /**
     * If {@code true}, this dependency is excluded from policy evaluation
     * entirely (still shown in reports per requirements.md Section 6.6).
     */
    public boolean isIgnore() {
        return ignore;
    }

    @Override
    public String toString() {
        return ignore ? "ignore" : "license=" + license;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OverrideConfig)) {
            return false;
        }
        OverrideConfig that = (OverrideConfig) o;
        return ignore == that.ignore && Objects.equals(license, that.license);
    }

    @Override
    public int hashCode() {
        return Objects.hash(license, ignore);
    }
}
