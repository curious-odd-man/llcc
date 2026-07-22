package com.github.curiousoddman.llcc.core.policypack;

/**
 * Thrown by {@link PolicyPackLoader} when a Policy Pack file can't be read
 * from disk, or its content isn't syntactically valid YAML at all.
 *
 * <p>Distinct from {@link PolicyPackValidationException}: this is "the YAML
 * parser itself choked", not "the YAML parsed fine but doesn't match the
 * Policy Pack schema" — same split as {@code core.policy.PolicyLoadException}
 * / {@code PolicyValidationException} and
 * {@code core.knowledgepack.KnowledgePackLoadException} / {@code KnowledgePackValidationException}.
 */
public class PolicyPackLoadException extends RuntimeException {

    public PolicyPackLoadException(String message) {
        super(message);
    }

    public PolicyPackLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
