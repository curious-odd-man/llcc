package com.github.curiousoddman.llcc.core.report;

/**
 * Thrown by a {@link ReportGenerator} when the underlying rendering library (Jackson for JSON,
 * StAX for XML) fails unexpectedly while serializing an already-valid {@link ReportModel}.
 *
 * <p>Since {@link ReportModel} is a closed, in-memory DTO built by {@link ReportModelFactory},
 * this should be rare in practice — there's no user input or I/O involved, just serialization of
 * data this module already validated. Wrapped as unchecked so the {@link ReportGenerator}
 * interface stays simple for the Phase 11 plugin adapters to call.
 */
public class ReportGenerationException extends RuntimeException {

    public ReportGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
