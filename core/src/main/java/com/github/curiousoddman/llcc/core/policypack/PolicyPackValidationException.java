package com.github.curiousoddman.llcc.core.policypack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Thrown when a Policy Pack is structurally invalid — either because
 * {@link PolicyPackLoader} found one or more schema violations in a single
 * document (e.g. a rule with no {@code reason}, or an unknown top-level
 * key), or because {@code PolicyPackResolver} (Phase 18) found a problem
 * that only shows up once {@code extends} chains are walked, such as a
 * cycle or a reference to an unknown parent pack id.
 *
 * <p>The single-document, schema-violation case collects every problem
 * found in one pass rather than failing on the first one — same shape as
 * {@code core.policy.PolicyValidationException} and
 * {@code core.knowledgepack.KnowledgePackValidationException} — via
 * {@link #PolicyPackValidationException(String, List)}. The
 * resolver-level case (one specific, already-fully-worded problem, e.g.
 * naming a full inheritance cycle) uses the simpler
 * {@link #PolicyPackValidationException(String)} instead.
 */
public class PolicyPackValidationException extends RuntimeException {

    private final String       source;
    private final List<String> errors;

    /**
     * A single, already-fully-worded validation problem (used by
     * {@code PolicyPackResolver} for inheritance-chain problems: cycles,
     * missing parent ids).
     */
    public PolicyPackValidationException(String message) {
        super(message);
        this.source = null;
        this.errors = List.of(message);
    }

    /**
     * One or more schema violations found while loading a single Policy
     * Pack document (used by {@link PolicyPackLoader}).
     */
    public PolicyPackValidationException(String source, List<String> errors) {
        super(buildMessage(source, errors));
        this.source = source;
        this.errors = List.copyOf(errors);
    }

    private static String buildMessage(String source, List<String> errors) {
        Objects.requireNonNull(errors, "errors must not be null");
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be empty");
        }
        StringBuilder message = new StringBuilder("Invalid policy pack in ").append(source)
                                                                            .append(':');
        for (String error : errors) {
            message.append("\n  - ")
                   .append(error);
        }
        return message.toString();
    }

    /**
     * Description of where the offending Policy Pack document came from,
     * if this exception was raised by {@link PolicyPackLoader} (a file
     * path, or a caller-supplied label for in-memory content). Empty for
     * resolver-level problems, which aren't tied to one specific document.
     */
    public Optional<String> getSource() {
        return Optional.ofNullable(source);
    }

    /**
     * Every schema violation found, in the order encountered. Always
     * non-empty; a single-message resolver-level exception reports that one
     * message as its sole entry.
     */
    public List<String> getErrors() {
        return errors;
    }
}
