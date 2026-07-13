package com.github.curiousoddman.llc.gradle;

import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * {@code licenseChecker { ... }} DSL extension (requirements.md Section 8).
 *
 * <p>Phase 0 placeholder — mapping into {@code core.config.LicenseCheckerConfig}
 * happens in Phase 11 of steps.md.
 */
public abstract class LicenseCheckerExtension {

    public abstract Property<String> getProjectLicense();

    public abstract RegularFileProperty getPolicyFile();

    public abstract Property<Boolean> getFailOnUnknown();

    public abstract ListProperty<String> getIncludeScopes();

    public abstract ListProperty<String> getExcludeScopes();

    public abstract ListProperty<String> getReportFormats();
}
