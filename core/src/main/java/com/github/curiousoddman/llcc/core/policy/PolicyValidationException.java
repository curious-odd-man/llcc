package com.github.curiousoddman.llcc.core.policy;

import java.util.List;
import java.util.Objects;

/**
 * Thrown by {@link PolicyLoader} when a policy document is valid YAML but
 * doesn't conform to the policy schema — e.g. {@code allow:} isn't a list,
 * an {@code overrides:} key isn't in {@code group:artifact} form, or
 * {@code unknown:} has an unrecognized value.
 *
 * <p>Collects every problem found in one pass rather than failing on the
 * first one, so a person fixing a policy file doesn't have to run the
 * loader repeatedly to find each mistake in turn.
 */
public class PolicyValidationException extends RuntimeException {

    private final String       source;
    private final List<String> errors;

    public PolicyValidationException(String source, List<String> errors) {
        super(buildMessage(source, errors));
        this.source = source;
        this.errors = List.copyOf(errors);
    }

    private static String buildMessage(String source, List<String> errors) {
        Objects.requireNonNull(errors, "errors must not be null");
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be empty");
        }
        StringBuilder message = new StringBuilder("Invalid policy in ").append(source)
                                                                       .append(':');
        for (String error : errors) {
            message.append("\n  - ")
                   .append(error);
        }
        return message.toString();
    }

    /**
     * Description of where the policy document came from (a file path, or
     * a caller-supplied label for in-memory content), for display in the
     * exception message.
     */
    public String getSource() {
        return source;
    }

    /**
     * Every schema violation found, in the order encountered. Always
     * non-empty.
     */
    public List<String> getErrors() {
        return errors;
    }
}
