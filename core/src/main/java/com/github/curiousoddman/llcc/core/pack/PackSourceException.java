package com.github.curiousoddman.llcc.core.pack;

/**
 * Thrown by a {@link PackSource} when a pack can't be listed or opened —
 * an I/O failure, a malformed directory layout, or a request for a
 * {@link PackIdentity} the source doesn't have. Unchecked, matching every
 * other pack-related exception in this codebase ({@code core.knowledgepack.KnowledgePackLoadException},
 * {@code core.policypack.PolicyPackLoadException}, etc.) — none of them
 * are checked, so this isn't either.
 *
 * <p>Deliberately doesn't distinguish "load" vs "validation" the way those
 * two do: a {@link PackSource} only deals in raw bytes/streams, never
 * parses YAML, so there's no schema-violation case for it to report.
 */
public class PackSourceException extends RuntimeException {

    public PackSourceException(String message) {
        super(message);
    }

    public PackSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
