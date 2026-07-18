package com.github.curiousoddman.llc.gradle;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llc.core.engine.EngineResult;
import com.github.curiousoddman.llc.core.engine.LicenseCheckEngine;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;
import com.github.curiousoddman.llc.core.report.ReportFormat;
import com.github.curiousoddman.llc.core.resolution.DependencyResolver;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;

/**
 * The {@code checkLicenses} task (requirements.md Section 6.8, Section 8): maps the
 * {@code licenseChecker} extension into {@code core.config.LicenseCheckerConfig}, runs the shared
 * {@code core.engine.LicenseCheckEngine}, prints the console report, writes any additionally
 * requested file-based report formats, and fails the build if policy evaluation found a
 * disallowed license.
 */
public class CheckLicensesTask extends DefaultTask {

    @TaskAction
    public void checkLicenses() {
        LicenseCheckerExtension extension = getProject().getExtensions().getByType(LicenseCheckerExtension.class);

        LicenseCheckerConfig config;
        try {
            config = GradleConfigMapper.toConfig(extension);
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

        getLogger().lifecycle(result.getRenderedReport(ReportFormat.CONSOLE).orElse(""));
        writeFileReports(result, extension.getOutputDirectory().get().getAsFile());

        if (result.hasFailures()) {
            throw new GradleException(
                    "License check failed: one or more dependencies have a disallowed license. "
                            + "See the report above for details.");
        }
    }

    private void writeFileReports(EngineResult result, File outputDirectory) {
        for (Map.Entry<ReportFormat, String> entry : result.getRenderedReports().entrySet()) {
            ReportFormat format = entry.getKey();
            if (!format.isFileBased()) {
                continue;
            }
            String extension = format.getFileExtension()
                    .orElseThrow(() -> new IllegalStateException("File-based format with no extension: " + format));
            try {
                Files.createDirectories(outputDirectory.toPath());
                Path reportFile = outputDirectory.toPath().resolve("license-report." + extension);
                Files.writeString(reportFile, entry.getValue());
            } catch (IOException e) {
                throw new GradleException(
                        "Failed to write " + format.getConfigValue() + " license report to "
                                + outputDirectory + ": " + e.getMessage(), e);
            }
        }
    }
}
