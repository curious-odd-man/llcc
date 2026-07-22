package com.github.curiousoddman.llcc.gradle;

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

    /**
     * Reference to a Policy Pack to evaluate against instead of
     * {@link #getPolicyFile()} (docs/implementation-plan-packs.md Phase 20),
     * e.g. {@code "apache-2.0"} for the latest version of a built-in pack,
     * or {@code "apache-2.0@1"} to pin a specific version. Mutually
     * exclusive with {@link #getPolicyFile()} — setting this clears
     * {@link #getPolicyFile()}'s convention default (see
     * {@link LicenseCheckerPlugin#apply}).
     */
    public abstract Property<String> getPolicyPack();

    /**
     * Additional Knowledge Packs to register alongside the built-in
     * {@code spdx-core} pack for alias resolution when using
     * {@link #getPolicyPack()}, in the same {@code "id"} / {@code "id@version"}
     * form. Has no effect on the {@link #getPolicyFile()} path.
     */
    public abstract ListProperty<String> getKnowledgePacks();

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
