package com.github.curiousoddman.llcc.core.knowledgepack;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Holds one or more loaded {@link KnowledgePack}s and answers factual
 * lookups against all of them combined (docs/implementation-plan-packs.md
 * Phase 16).
 *
 * <p>Packs are consulted in registration order; for {@link #resolveAlias}
 * and {@link #factsFor}, the first pack with a match wins. This lets a
 * caller layer an organization-specific pack ahead of {@link #buildIn()}'s
 * bundled {@code spdx-core} pack to override or extend individual facts,
 * simply by registering it first.
 *
 * <p>{@link #detectionHints()} exists so Phase 7's LICENSE-file scanning can
 * eventually consult it as an additional, higher-priority-optional source
 * <em>alongside</em> the v1 hardcoded {@code core.discovery.LicenseTextFingerprints}
 * / {@code FreeTextLicenseNames} tables — this class does not replace or
 * rip those out; wiring registry-provided hints into discovery is a
 * separate follow-up once the built-in pack's {@code detection:} coverage
 * is verified equal or better.
 */
public final class KnowledgePackRegistry {

    private static final String BUILT_IN_RESOURCE_PATH = "/knowledge-packs/spdx-core/1.0.0.yml";

    private final List<KnowledgePack> packs;

    public KnowledgePackRegistry(List<KnowledgePack> packs) {
        this.packs = List.copyOf(Objects.requireNonNull(packs, "packs must not be null"));
    }

    /**
     * Convenience factory for registering packs inline, e.g.
     * {@code KnowledgePackRegistry.of(orgPack, KnowledgePackRegistry.buildIn().getPacks().get(0))}.
     */
    public static KnowledgePackRegistry of(KnowledgePack... packs) {
        return new KnowledgePackRegistry(Arrays.asList(packs));
    }

    /**
     * Loads the plugin's bundled {@code spdx-core} Knowledge Pack from the
     * classpath (packaged at {@value #BUILT_IN_RESOURCE_PATH}) and returns a
     * registry containing just that one pack.
     *
     * @throws IllegalStateException            if the bundled resource is missing —
     *                                          this indicates a broken build/packaging,
     *                                          not a user-facing configuration error
     * @throws KnowledgePackValidationException if the bundled resource
     *                                          exists but fails schema validation —
     *                                          also a packaging bug, surfaced loudly
     *                                          rather than silently degrading
     */
    public static KnowledgePackRegistry buildIn() {
        String yaml;
        try (InputStream in = KnowledgePackRegistry.class.getResourceAsStream(BUILT_IN_RESOURCE_PATH)) {
            if (in == null) {
                throw new IllegalStateException(
                        "Bundled knowledge pack resource is missing from the classpath: " + BUILT_IN_RESOURCE_PATH);
            }
            yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read bundled knowledge pack resource: " + BUILT_IN_RESOURCE_PATH, e);
        }
        KnowledgePack pack = new YamlKnowledgePackLoader().loadFromString(yaml, BUILT_IN_RESOURCE_PATH);
        return new KnowledgePackRegistry(List.of(pack));
    }

    /**
     * The packs backing this registry, in registration order.
     */
    public List<KnowledgePack> getPacks() {
        return packs;
    }

    /**
     * Resolves a raw, free-text license label to an SPDX identifier by
     * checking each registered pack's {@link KnowledgePack#getAliases()} in
     * registration order; the first match wins. Case-sensitive exact match,
     * same as {@code core.policy.Policy#resolveAlias} — alias keys are
     * arbitrary free-text labels, not SPDX identifiers, so case-insensitive
     * matching would risk false positives.
     */
    public Optional<String> resolveAlias(String rawLabel) {
        if (rawLabel == null) {
            return Optional.empty();
        }
        for (KnowledgePack pack : packs) {
            String resolved = pack.getAliases()
                                  .get(rawLabel);
            if (resolved != null) {
                return Optional.of(resolved);
            }
        }
        return Optional.empty();
    }

    /**
     * Looks up the factual metadata for an SPDX identifier by checking each
     * registered pack's {@link KnowledgePack#getLicenses()} in registration
     * order; the first match wins.
     */
    public Optional<LicenseFact> factsFor(String spdxId) {
        if (spdxId == null) {
            return Optional.empty();
        }
        for (KnowledgePack pack : packs) {
            LicenseFact fact = pack.getLicenses()
                                   .get(spdxId);
            if (fact != null) {
                return Optional.of(fact);
            }
        }
        return Optional.empty();
    }

    /**
     * Combines the {@code detection:} substring hints of every registered
     * pack, keyed by license identifier. Where more than one pack documents
     * hints for the same identifier, the earliest-registered pack's list
     * wins in full (lists aren't merged), consistent with {@link #resolveAlias}
     * and {@link #factsFor}'s registration-order precedence.
     */
    public Map<String, List<String>> detectionHints() {
        Map<String, List<String>> combined = new LinkedHashMap<>();
        for (KnowledgePack pack : packs) {
            for (Map.Entry<String, List<String>> entry : pack.getDetection()
                                                             .entrySet()) {
                combined.putIfAbsent(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(combined);
    }
}
