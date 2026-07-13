package com.github.curiousoddman.llc.core.dependency;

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
    OPTIONAL
}
