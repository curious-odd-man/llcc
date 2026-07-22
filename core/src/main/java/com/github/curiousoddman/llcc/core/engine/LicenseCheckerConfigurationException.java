package com.github.curiousoddman.llcc.core.engine;

/**
 * Thrown by {@link LicenseCheckEngine} when a {@code core.config.LicenseCheckerConfig} is
 * missing something the engine needs to run at all — e.g. no {@code policyFile} configured, or
 * an unrecognized {@code reportFormats} entry (requirements.md Section 8).
 *
 * <p>Distinct from {@code core.policy.PolicyLoadException}/{@code PolicyValidationException}:
 * this is "the configuration itself is incomplete or malformed", not "the policy file's content
 * failed to parse or validate". Both Gradle and Maven adapters can catch this specifically to
 * report a clean, build-tool-native configuration error rather than a raw stack trace.
 */
public class LicenseCheckerConfigurationException extends RuntimeException {

    public LicenseCheckerConfigurationException(String message) {
        super(message);
    }

    public LicenseCheckerConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
