package com.github.curiousoddman.llcc.core.policypack;

import java.util.Objects;

/**
 * A single problem found by {@link PolicyPackValidator}
 * (requirements-policy-packs.md §13 "Validation"). Unlike
 * {@link PolicyPackLoadException}/{@link PolicyPackValidationException},
 * which fail fast at engine-run time, {@code PolicyPackValidator} collects
 * every problem it finds — this class is the structured element of that
 * list, for tooling/IDE-lint use cases (e.g. reporting every problem in a
 * custom org policy pack at once, rather than making the author fix one
 * thing at a time and re-run).
 */
public final class ValidationProblem {

    /**
     * Which of requirements-policy-packs.md §13's checks this problem came
     * from.
     */
    public enum Category {
        /**
         * The document isn't syntactically valid YAML at all.
         */
        INVALID_YAML,
        /**
         * Well-formed YAML that doesn't conform to the Policy Pack schema,
         * for reasons other than the more specific categories below (e.g. an
         * unknown top-level key, a missing {@code reason}).
         */
        SCHEMA,
        /**
         * The same license identifier has more than one {@code licenses:}
         * entry (case-insensitively) — only the last one SnakeYAML
         * constructs is actually used; the rest are silently discarded.
         */
        DUPLICATE_RULE,
        /**
         * A {@code licenses} key, {@code extends} value, or {@code aliases}
         * target isn't syntactically valid SPDX.
         */
        INVALID_SPDX_IDENTIFIER,
        /**
         * A rule's {@code action} (or {@code unknown.action}) isn't one of
         * the supported decision types.
         */
        UNSUPPORTED_DECISION_TYPE,
        /**
         * {@code extends} names a pack id the supplied lookup function
         * couldn't resolve.
         */
        MISSING_PARENT,
        /**
         * The {@code extends} chain, once walked, refers back to a pack
         * already in the chain.
         */
        CIRCULAR_INHERITANCE
    }

    private final Category category;
    private final String   message;

    public ValidationProblem(Category category, String message) {
        this.category = Objects.requireNonNull(category, "category must not be null");
        this.message = Objects.requireNonNull(message, "message must not be null");
    }

    public Category getCategory() {
        return category;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "[" + category + "] " + message;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ValidationProblem)) {
            return false;
        }
        ValidationProblem that = (ValidationProblem) o;
        return category == that.category && message.equals(that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(category, message);
    }
}
