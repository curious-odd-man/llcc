package com.github.curiousoddman.llcc.core.knowledgepack;

/**
 * Thrown by {@link KnowledgePackLoader} when a Knowledge Pack file can't be
 * read from disk, or its content isn't syntactically valid YAML at all.
 *
 * <p>Distinct from {@link KnowledgePackValidationException}: this is "the
 * YAML parser itself choked", not "the YAML parsed fine but doesn't match
 * the Knowledge Pack schema" — same split as
 * {@code core.policy.PolicyLoadException} / {@code PolicyValidationException}.
 */
public class KnowledgePackLoadException extends RuntimeException {

    public KnowledgePackLoadException(String message) {
        super(message);
    }

    public KnowledgePackLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
