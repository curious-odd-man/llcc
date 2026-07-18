package com.github.curiousoddman.llc.gradle;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * {@code licenseChecker { ... }} DSL extension (requirements.md Section 8).
 *
 * <p>Conventions (default values) are applied by {@link LicenseCheckerPlugin#apply}, not here —
 * an abstract Gradle extension class only declares the shape of the DSL, not its defaults.
 */
public abstract class LicenseCheckerExtension {

    public abstract Property<String> getProjectLicense();

    public abstract RegularFileProperty getPolicyFile();

    public abstract Property<Boolean> getFailOnUnknown();

    public abstract ListProperty<String> getIncludeScopes();

    public abstract ListProperty<String> getExcludeScopes();

    public abstract ListProperty<String> getReportFormats();

    /**
     * Where file-based report formats ({@code json}/{@code xml}/{@code markdown}/{@code html})
     * are written; not exercised by {@code console}, which only ever goes to the build log
     * (implementation decision — not specified verbatim in requirements.md's abbreviated example
     * DSL, but every file-based format needs a destination).
     */
    public abstract DirectoryProperty getOutputDirectory();
}
