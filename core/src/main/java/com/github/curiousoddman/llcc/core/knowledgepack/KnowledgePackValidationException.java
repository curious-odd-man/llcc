package com.github.curiousoddman.llcc.core.knowledgepack;

import java.util.List;
import java.util.Objects;

/**
 * Thrown by {@link KnowledgePackLoader} when a Knowledge Pack document is
 * valid YAML but doesn't conform to the Knowledge Pack schema — e.g.
 * {@code licenses:} isn't a mapping, a {@code copyleft:} value is
 * unrecognized, or a top-level key is misspelled.
 *
 * <p>Collects every problem found in one pass rather than failing on the
 * first one, so a person fixing a pack file doesn't have to run the loader
 * repeatedly to find each mistake in turn — same shape as
 * {@code core.policy.PolicyValidationException}.
 */
public class KnowledgePackValidationException extends RuntimeException {

    private final String       source;
    private final List<String> errors;

    public KnowledgePackValidationException(String source, List<String> errors) {
        super(buildMessage(source, errors));
        this.source = source;
        this.errors = List.copyOf(errors);
    }

    private static String buildMessage(String source, List<String> errors) {
        Objects.requireNonNull(errors, "errors must not be null");
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be empty");
        }
        StringBuilder message = new StringBuilder("Invalid knowledge pack in ").append(source)
                                                                               .append(':');
        for (String error : errors) {
            message.append("\n  - ")
                   .append(error);
        }
        return message.toString();
    }

    /**
     * Description of where the Knowledge Pack document came from (a file
     * path, or a caller-supplied label for in-memory content), for display
     * in the exception message.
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
