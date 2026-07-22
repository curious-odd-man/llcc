package com.github.curiousoddman.llcc.core.resolution;

/**
 * Thrown by a {@link DependencyResolver} when the underlying build tool
 * can't resolve its dependency graph (e.g. a repository is unreachable, or
 * a version conflict the build tool itself refuses to resolve).
 *
 * <p>Deliberately unchecked: a resolution failure here means the build
 * itself is already broken in a way unrelated to licensing, so it should
 * surface immediately rather than forcing every caller in the pipeline to
 * declare it.
 */
public class DependencyResolutionException extends RuntimeException {

    public DependencyResolutionException(String message) {
        super(message);
    }

    public DependencyResolutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
