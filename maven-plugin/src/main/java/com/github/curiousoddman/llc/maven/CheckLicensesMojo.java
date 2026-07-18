package com.github.curiousoddman.llc.maven;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llc.core.engine.EngineResult;
import com.github.curiousoddman.llc.core.engine.LicenseCheckEngine;
import com.github.curiousoddman.llc.core.engine.LicenseCheckerConfigurationException;
import com.github.curiousoddman.llc.core.report.ReportFormat;
import com.github.curiousoddman.llc.core.resolution.DependencyResolver;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * {@code mvn license:check} goal (requirements.md Section 6.8, Section 8; steps.md Phase 11):
 * maps this Mojo's parameters into {@code core.config.LicenseCheckerConfig}, runs the shared
 * {@code core.engine.LicenseCheckEngine}, prints the console report, writes any additionally
 * requested file-based report formats, and fails the build if policy evaluation found a
 * disallowed license.
 *
 * <p>{@code requiresDependencyResolution = ResolutionScope.TEST} resolves the widest scope this
 * plugin can request ({@code includeScopes}/{@code excludeScopes} then narrow it per-run) — see
 * {@link MavenDependencyResolver}'s class javadoc for why this can't be enforced defensively at
 * the adapter level.
 */
@Mojo(name = "check", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true,
        requiresDependencyResolution = ResolutionScope.TEST)
public class CheckLicensesMojo extends AbstractMojo {

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    @Parameter(property = "licenseChecker.projectLicense")
    private String projectLicense;

    @Parameter(property = "licenseChecker.policyFile", defaultValue = "${project.basedir}/licenses.yml")
    private File policyFile;

    @Parameter(property = "licenseChecker.failOnUnknown", defaultValue = "false")
    private boolean failOnUnknown;

    @Parameter(property = "licenseChecker.includeScopes")
    private List<String> includeScopes = new ArrayList<>();

    @Parameter(property = "licenseChecker.excludeScopes")
    private List<String> excludeScopes = new ArrayList<>();

    @Parameter(property = "licenseChecker.reportFormats")
    private List<String> reportFormats = new ArrayList<>();

    @Parameter(property = "licenseChecker.outputDirectory", defaultValue = "${project.build.directory}/license-checker")
    private File outputDirectory;

    @Parameter(property = "licenseChecker.skip", defaultValue = "false")
    private boolean skip;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        if (skip) {
            getLog().info("licenseChecker.skip is set to true; skipping license check.");
            return;
        }

        LicenseCheckerConfig config;
        try {
            config = MavenConfigMapper.toConfig(
                    projectLicense, policyFile, failOnUnknown, includeScopes, excludeScopes, reportFormats);
        } catch (LicenseCheckerConfigurationException e) {
            throw new MojoExecutionException("license-checker configuration error: " + e.getMessage(), e);
        }

        DependencyResolver resolver = new MavenDependencyResolver(project);
        Function<Dependency, LicenseDiscoveryContext> discoveryContextFactory =
                new MavenLicenseDiscoveryContextFactory(project);
        LicenseCheckEngine engine = new LicenseCheckEngine(resolver, discoveryContextFactory);

        EngineResult result;
        try {
            result = engine.run(config);
        } catch (LicenseCheckerConfigurationException e) {
            throw new MojoExecutionException("license-checker configuration error: " + e.getMessage(), e);
        }

        getLog().info(result.getRenderedReport(ReportFormat.CONSOLE).orElse(""));
        writeFileReports(result);

        if (result.hasFailures()) {
            throw new MojoFailureException(
                    "License check failed: one or more dependencies have a disallowed license. "
                            + "See the report above for details.");
        }
    }

    private void writeFileReports(EngineResult result) throws MojoExecutionException {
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
                throw new MojoExecutionException(
                        "Failed to write " + format.getConfigValue() + " license report to "
                                + outputDirectory + ": " + e.getMessage(), e);
            }
        }
    }
}
