package com.github.curiousoddman.llcc.core.policypack;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Holds a set of loaded {@link PolicyPack}s and looks them up by id (the
 * {@code String id -> Optional<PolicyPack>} function {@link PolicyPackResolver}
 * needs) — analogous to {@code core.knowledgepack.KnowledgePackRegistry},
 * but keyed by id <em>and</em> version, since a Policy Pack's plain-integer
 * {@code version} (Phase 17) is meaningful for lookup here in a way
 * Knowledge Pack versions currently aren't.
 *
 * <p>Later-registered packs take precedence over earlier ones for the same
 * {@code (id, version)} pair — see {@link #withAdditional}, which is how a
 * filesystem- or organization-published pack overrides a bundled one.
 */
public final class PolicyPackRegistry {

    /**
     * The initial built-in set (requirements-policy-packs.md §4 "Recommended
     * initial set"). Later additions (EPL-2.0, LGPL-2.1, LGPL-3.0, GPL-2.0,
     * GPL-3.0, AGPL-3.0) are deliberately deferred as standalone packs per
     * docs/implementation-plan-packs.md Phase 18 — these five's own
     * {@code licenses:} rules already reference those six licenses as rule
     * targets.
     */
    private static final List<PackIdentity> BUILT_IN_PACKS = List.of(
            new PackIdentity("mit", 1),
            new PackIdentity("apache-2.0", 1),
            new PackIdentity("bsd-2-clause", 1),
            new PackIdentity("bsd-3-clause", 1),
            new PackIdentity("mpl-2.0", 1)
    );

    private final Map<String, NavigableMap<Integer, PolicyPack>> packsById;

    public PolicyPackRegistry(List<PolicyPack> packs) {
        Objects.requireNonNull(packs, "packs must not be null");
        Map<String, NavigableMap<Integer, PolicyPack>> byId = new LinkedHashMap<>();
        for (PolicyPack pack : packs) {
            String id = pack.getId()
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Every policy pack registered in a PolicyPackRegistry must have an 'id': " + pack));
            int version = pack.getVersion()
                              .orElseThrow(() -> new IllegalArgumentException(
                                      "Every policy pack registered in a PolicyPackRegistry must have a 'version': " + pack));
            byId.computeIfAbsent(id, k -> new TreeMap<>())
                .put(version, pack);
        }
        this.packsById = byId;
    }

    /**
     * Loads the plugin's bundled built-in Policy Packs from the classpath
     * (packaged at {@code /policy-packs/<id>/<version>.yml}, mirroring the
     * Knowledge Pack path convention from Phase 16) and returns a registry
     * containing just those.
     *
     * @throws IllegalStateException         if a bundled resource is
     *                                       missing — this indicates a
     *                                       broken build/packaging, not a
     *                                       user-facing configuration error
     * @throws PolicyPackValidationException if a bundled resource exists
     *                                       but fails schema validation —
     *                                       also a packaging bug
     */
    public static PolicyPackRegistry buildIn() {
        YamlPolicyPackLoader loader = new YamlPolicyPackLoader();
        List<PolicyPack>     packs  = new ArrayList<>();
        for (PackIdentity identity : BUILT_IN_PACKS) {
            String resourcePath = "/policy-packs/" + identity.getId() + "/" + identity.getVersion() + ".yml";
            String yaml;
            try (InputStream in = PolicyPackRegistry.class.getResourceAsStream(resourcePath)) {
                if (in == null) {
                    throw new IllegalStateException(
                            "Bundled policy pack resource is missing from the classpath: " + resourcePath);
                }
                yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("Could not read bundled policy pack resource: " + resourcePath, e);
            }
            packs.add(loader.loadFromString(yaml, resourcePath));
        }
        return new PolicyPackRegistry(packs);
    }

    /**
     * Looks up the latest (highest-versioned) registered pack for {@code id}.
     */
    public Optional<PolicyPack> lookup(String id) {
        if (id == null) {
            return Optional.empty();
        }
        NavigableMap<Integer, PolicyPack> versions = packsById.get(id);
        if (versions == null || versions.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(versions.lastEntry()
                                   .getValue());
    }

    /**
     * Looks up one specific version of a registered pack.
     */
    public Optional<PolicyPack> lookup(String id, int version) {
        if (id == null) {
            return Optional.empty();
        }
        NavigableMap<Integer, PolicyPack> versions = packsById.get(id);
        if (versions == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(versions.get(version));
    }

    /**
     * Returns a new registry with {@code additionalPacks} layered on top of
     * this one's — for the same {@code (id, version)}, the additional pack
     * wins, so a filesystem- or organization-published pack can override a
     * bundled built-in one.
     */
    public PolicyPackRegistry withAdditional(List<PolicyPack> additionalPacks) {
        Objects.requireNonNull(additionalPacks, "additionalPacks must not be null");
        List<PolicyPack> combined = new ArrayList<>();
        for (NavigableMap<Integer, PolicyPack> versions : packsById.values()) {
            combined.addAll(versions.values());
        }
        combined.addAll(additionalPacks);
        return new PolicyPackRegistry(combined);
    }

    /**
     * Every registered pack, in no particular guaranteed order beyond
     * grouping by id.
     */
    public List<PolicyPack> getPacks() {
        List<PolicyPack> all = new ArrayList<>();
        for (NavigableMap<Integer, PolicyPack> versions : packsById.values()) {
            all.addAll(versions.values());
        }
        return Collections.unmodifiableList(all);
    }
}
