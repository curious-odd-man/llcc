package com.github.curiousoddman.llcc.core.dependency;

import java.util.Locale;
import java.util.Objects;

/**
 * Build-tool-agnostic dependency scope (requirements.md Section 6.1).
 *
 * <p>Gradle and Maven each have their own native scope/configuration names;
 * plugin adapters (Phase 6, Phase 7) are responsible for mapping those onto
 * this shared set so that {@code includeScopes} / {@code excludeScopes}
 * config (requirements.md Section 8) behaves identically across both build
 * tools.
 */
public enum DependencyScope {

    COMPILE,
    RUNTIME,
    TEST,
    PROVIDED,
    OPTIONAL;

    /**
     * Parses one entry of the {@code includeScopes}/{@code excludeScopes} config lists
     * (requirements.md Section 8, e.g. {@code listOf("compile", "runtime")}), case-insensitively.
     *
     * @throws IllegalArgumentException if {@code raw} doesn't match any known scope; the message
     *                                  lists the accepted values, for use directly in a plugin
     *                                  configuration validation error (steps.md Phase 11).
     */
    public static DependencyScope fromConfigValue(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String normalized = raw.trim()
                               .toUpperCase(Locale.ROOT);
        for (DependencyScope scope : values()) {
            if (scope.name()
                     .equals(normalized)) {
                return scope;
            }
        }
        throw new IllegalArgumentException(
                "Unknown dependency scope '" + raw + "'; expected one of: compile, runtime, test, provided, optional");
    }
}
