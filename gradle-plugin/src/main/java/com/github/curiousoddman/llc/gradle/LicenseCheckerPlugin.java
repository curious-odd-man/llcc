package com.github.curiousoddman.llc.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;

/**
 * Registers the {@code licenseChecker} extension and the {@code checkLicenses}
 * task (requirements.md Section 8, Section 6.8).
 *
 * <p>Phase 0 placeholder — task wiring and extension mapping into
 * {@code core.config} happen in Phase 11 of steps.md.
 */
public class LicenseCheckerPlugin implements Plugin<Project> {

    @Override
    public void apply(Project project) {
        project.getExtensions().create("licenseChecker", LicenseCheckerExtension.class);
        // checkLicenses task registration: Phase 11.
    }
}
