package com.github.curiousoddman.llc.core.knowledgepack;

import java.nio.file.Path;

/**
 * Loads a {@link KnowledgePack} from a Knowledge Pack YAML document
 * (docs/knowledge-packs.md). v1 ships {@link YamlKnowledgePackLoader}; this
 * interface exists so the format could be swapped or extended without
 * touching callers — same rationale as {@code core.policy.PolicyLoader}.
 */
public interface KnowledgePackLoader {

    /**
     * @throws KnowledgePackLoadException       if {@code packFile} can't be
     *                                           read, or its content isn't
     *                                           valid YAML
     * @throws KnowledgePackValidationException if the YAML is well-formed
     *                                           but doesn't conform to the
     *                                           Knowledge Pack schema
     */
    KnowledgePack load(Path packFile);

    /**
     * Same as {@link #load(Path)} but from an in-memory string, for callers
     * that already have the content (and for tests that don't want to touch
     * the filesystem).
     *
     * @param yamlContent       the Knowledge Pack document text
     * @param sourceDescription a human-readable label for where this came
     *                          from, used in exception messages (e.g. a
     *                          file path, or {@code "<inline pack>"})
     */
    KnowledgePack loadFromString(String yamlContent, String sourceDescription);
}
