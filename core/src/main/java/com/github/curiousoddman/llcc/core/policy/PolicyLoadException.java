package com.github.curiousoddman.llcc.core.policy;

/**
 * Thrown by {@link PolicyLoader} when a policy file can't be read from
 * disk, or its content isn't syntactically valid YAML at all.
 *
 * <p>Distinct from {@link PolicyValidationException}: this is "the YAML
 * parser itself choked", not "the YAML parsed fine but doesn't match the
 * policy schema".
 */
public class PolicyLoadException extends RuntimeException {

    public PolicyLoadException(String message) {
        super(message);
    }

    public PolicyLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
