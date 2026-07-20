package com.github.curiousoddman.llc.core.policypack;

import java.nio.file.Path;

/**
 * Loads a single, as-yet-unresolved {@link PolicyPack} from a Policy Pack
 * YAML document (requirements-policy-packs.md §5). v1 ships
 * {@link YamlPolicyPackLoader}; this interface exists so the format could be
 * swapped or extended without touching callers — same rationale as
 * {@code core.policy.PolicyLoader} and {@code core.knowledgepack.KnowledgePackLoader}.
 *
 * <p>Does not walk {@code extends} chains — that's {@code PolicyPackResolver}'s
 * job (Phase 18), which needs a source-agnostic {@code String id ->
 * Optional<PolicyPack>} lookup this interface deliberately doesn't provide.
 */
public interface PolicyPackLoader {

    /**
     * @throws PolicyPackLoadException       if {@code packFile} can't be
     *                                        read, or its content isn't
     *                                        valid YAML
     * @throws PolicyPackValidationException if the YAML is well-formed but
     *                                        doesn't conform to the Policy
     *                                        Pack schema
     */
    PolicyPack load(Path packFile);

    /**
     * Same as {@link #load(Path)} but from an in-memory string, for callers
     * that already have the content (and for tests that don't want to
     * touch the filesystem).
     *
     * @param yamlContent       the Policy Pack document text
     * @param sourceDescription a human-readable label for where this came
     *                          from, used in exception messages (e.g. a
     *                          file path, or {@code "<inline pack>"})
     */
    PolicyPack loadFromString(String yamlContent, String sourceDescription);
}
