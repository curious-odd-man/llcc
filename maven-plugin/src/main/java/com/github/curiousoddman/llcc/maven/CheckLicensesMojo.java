package com.github.curiousoddman.llcc.maven;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.engine.EngineResult;
import com.github.curiousoddman.llcc.core.engine.LicenseCheckEngine;
import com.github.curiousoddman.llcc.core.engine.LicenseCheckerConfigurationException;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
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
 *
 * <p><b>Behavior change (docs/implementation-plan-packs.md Phase 20):</b> {@code policyFile} no
 * longer defaults to {@code ${project.basedir}/licenses.yml}. It's now mutually exclusive with
 * {@code policyPack} — exactly one must be set — and a fixed default would make it always
 * "present" even when a person only configured {@code policyPack}, defeating that mutual
 * exclusivity entirely. A project relying on the old implicit default must now add
 * {@code <policyFile>${project.basedir}/licenses.yml</policyFile>} explicitly (or switch to
 * {@code <policyPack>}).
 */
@Mojo(name = "check", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true,
        requiresDependencyResolution = ResolutionScope.TEST)
public class CheckLicensesMojo extends AbstractMojo {

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    @Parameter(property = "licenseChecker.projectLicense")
    private String projectLicense;

    @Parameter(property = "licenseChecker.policyFile")
    private File policyFile;

    /**
     * Reference to a Policy Pack to evaluate against instead of {@link #policyFile}
     * (docs/implementation-plan-packs.md Phase 20), e.g. {@code "apache-2.0"} for the latest
     * version of a built-in pack, or {@code "apache-2.0@1"} to pin a specific version. Mutually
     * exclusive with {@link #policyFile}.
     */
    @Parameter(property = "licenseChecker.policyPack")
    private String policyPack;

    /**
     * Additional Knowledge Packs to register alongside the built-in {@code spdx-core} pack for
     * alias resolution when using {@link #policyPack}, in the same {@code "id"} / {@code "id@version"}
     * form. Has no effect on the {@link #policyFile} path.
     */
    @Parameter(property = "licenseChecker.knowledgePacks")
    private List<String> knowledgePacks = new ArrayList<>();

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
                    projectLicense, policyFile, policyPack, knowledgePacks, failOnUnknown,
                    includeScopes, excludeScopes, reportFormats);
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

        getLog().info(result.getRenderedReport(ReportFormat.CONSOLE)
                            .orElse(""));
        writeFileReports(result);

        if (result.hasFailures()) {
            throw new MojoFailureException(
                    "License check failed: one or more dependencies have a disallowed license. "
                            + "See the report above for details.");
        }
    }

    private void writeFileReports(EngineResult result) throws MojoExecutionException {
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
                throw new MojoExecutionException(
                        "Failed to write " + format.getConfigValue() + " license report to "
                                + outputDirectory + ": " + e.getMessage(), e);
            }
        }
    }
}
