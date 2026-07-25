package com.github.curiousoddman.llcc.gradle;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.engine.EngineResult;
import com.github.curiousoddman.llcc.core.engine.LicenseCheckEngine;
import com.github.curiousoddman.llcc.core.engine.LicenseCheckerConfigurationException;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;

/**
 * The {@code checkLicenses} task (requirements.md Section 6.8, Section 8): maps its properties
 * (wired from the {@code licenseChecker} extension by {@link LicenseCheckerPlugin}) into
 * {@code core.config.LicenseCheckerConfig}, runs the shared {@code core.engine.LicenseCheckEngine},
 * prints the console report, writes any additionally requested file-based report formats, and
 * fails the build if policy evaluation found a disallowed license.
 *
 * <p>Declared as Gradle-managed {@code @Input}/{@code @InputFile}/{@code @OutputDirectory}
 * properties, rather than reading the extension directly at execution time, so Gradle can skip
 * re-running this task when nothing it depends on has changed (requirements.md Section 13
 * "Incremental execution where supported"). {@link #getPolicyFile()} is {@code @Optional} since
 * docs/implementation-plan-packs.md Phase 20 made it mutually exclusive with {@link #getPolicyPack()}
 * — exactly one must resolve to a value, which {@code core.engine.LicenseCheckEngine} validates
 * (surfacing as a {@code LicenseCheckerConfigurationException}, caught below and rethrown as a
 * {@link GradleException}) rather than Gradle's own task-input validation, since which one is
 * required depends on the other property's value rather than being fixed.
 */
@CacheableTask
public abstract class CheckLicensesTask extends DefaultTask {

    private static final List<String> CANDIDATE_CLASSPATH_CONFIGURATIONS = List.of(
            "compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath");

    public CheckLicensesTask() {
        // Best-effort extra input: lets Gradle also invalidate this task's up-to-date state when
        // the resolved dependency graph changes, even though which configurations exist isn't
        // known until other plugins have configured the project — so this can't be a simple
        // annotated @Classpath property and is instead registered lazily here in the constructor.
        getInputs().files((Callable<FileCollection>) this::resolvedDependencyFiles)
                   .withPropertyName("resolvedDependencyFiles")
                   .withPathSensitivity(PathSensitivity.NAME_ONLY)
                   .optional(true);
    }

    @InputFile
    @Optional
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getPolicyFile();

    @Input
    @Optional
    public abstract Property<String> getPolicyPack();

    @Input
    public abstract ListProperty<String> getKnowledgePacks();

    @Input
    @Optional
    public abstract Property<String> getProjectLicense();

    @Input
    public abstract Property<Boolean> getFailOnUnknown();

    @Input
    public abstract ListProperty<String> getIncludeScopes();

    @Input
    public abstract ListProperty<String> getExcludeScopes();

    @Input
    public abstract ListProperty<String> getReportFormats();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @TaskAction
    public void checkLicenses() {
        LicenseCheckerConfig config;
        try {
            config = toConfig();
        } catch (LicenseCheckerConfigurationException e) {
            throw new GradleException("licenseChecker configuration error: " + e.getMessage(), e);
        }

        DependencyResolver resolver = new GradleDependencyResolver(getProject());
        Function<Dependency, LicenseDiscoveryContext> discoveryContextFactory =
                new GradleLicenseDiscoveryContextFactory(getProject());
        LicenseCheckEngine engine = new LicenseCheckEngine(resolver, discoveryContextFactory);

        EngineResult result;
        try {
            result = engine.run(config);
        } catch (LicenseCheckerConfigurationException e) {
            throw new GradleException("licenseChecker configuration error: " + e.getMessage(), e);
        }

        getLogger().lifecycle(result.getRenderedReport(ReportFormat.CONSOLE)
                                    .orElse(""));
        writeFileReports(result, getOutputDirectory().get()
                                                     .getAsFile());

        if (result.hasFailures()) {
            throw new GradleException(
                    "License check failed: one or more dependencies have a disallowed license. "
                            + "See the report above for details.");
        }
    }

    private LicenseCheckerConfig toConfig() {
        return GradleConfigMapper.toConfig(
                getProjectLicense().getOrNull(),
                getPolicyFile().isPresent() ? getPolicyFile().get()
                                                             .getAsFile() : null,
                getPolicyPack().getOrNull(),
                getKnowledgePacks().getOrElse(List.of()),
                getFailOnUnknown().getOrElse(false),
                getIncludeScopes().getOrElse(List.of()),
                getExcludeScopes().getOrElse(List.of()),
                getReportFormats().getOrElse(List.of()));
    }

    private FileCollection resolvedDependencyFiles() {
        ConfigurableFileCollection files = getProject().files();
        for (String configurationName : CANDIDATE_CLASSPATH_CONFIGURATIONS) {
            Configuration configuration = getProject().getConfigurations()
                                                      .findByName(configurationName);
            if (configuration != null && configuration.isCanBeResolved()) {
                files.from(configuration);
            }
        }
        return files;
    }

    private void writeFileReports(EngineResult result, File outputDirectory) {
        for (Map.Entry<ReportFormat, String> entry : result.getRenderedReports()
                                                           .entrySet()) {
            ReportFormat format = entry.getKey();
            if (!format.isFileBased()) {
                continue;
            }
            String extension = format.getFileExtension()
                                     .orElseThrow(() -> new IllegalStateException("File-based format with no extension: " + format));
            try {
                Files.createDirectories(outputDirectory.toPath());
                Path reportFile = outputDirectory.toPath()
                                                 .resolve("license-report." + extension);
                Files.writeString(reportFile, entry.getValue());
            } catch (IOException e) {
                throw new GradleException(
                        "Failed to write " + format.getConfigValue() + " license report to "
                                + outputDirectory + ": " + e.getMessage(), e);
            }
        }
    }
}
