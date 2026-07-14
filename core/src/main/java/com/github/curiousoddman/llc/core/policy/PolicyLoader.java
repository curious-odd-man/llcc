package com.github.curiousoddman.llc.core.policy;

import java.nio.file.Path;

/**
 * Loads a {@link Policy} from a user-authored {@code licenses.yml}
 * (requirements.md §6.4). v1 ships {@link YamlPolicyLoader}; this interface
 * exists so the format could be swapped or extended (e.g. JSON, or a
 * future Policy Pack loader) without touching callers.
 */
public interface PolicyLoader {

    /**
     * @throws PolicyLoadException       if {@code policyFile} can't be read,
     *                                    or its content isn't valid YAML
     * @throws PolicyValidationException if the YAML is well-formed but
     *                                    doesn't conform to the policy schema
     */
    Policy load(Path policyFile);

    /**
     * Same as {@link #load(Path)} but from an in-memory string, for
     * callers that already have the content (and for tests that don't want
     * to touch the filesystem).
     *
     * @param yamlContent       the policy document text
     * @param sourceDescription a human-readable label for where this came
     *                          from, used in exception messages (e.g. a
     *                          file path, or {@code "<inline policy>"})
     */
    Policy loadFromString(String yamlContent, String sourceDescription);
}
