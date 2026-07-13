package com.github.curiousoddman.llc.maven;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/**
 * {@code mvn license:check} goal (requirements.md Section 6.8, Section 8).
 *
 * <p>Phase 0 placeholder — resolves nothing and evaluates nothing yet.
 * Real dependency resolution + core engine wiring happens in Phase 7 and
 * Phase 11 of steps.md.
 */
@Mojo(name = "check", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public class CheckLicensesMojo extends AbstractMojo {

    @Parameter(property = "licenseChecker.projectLicense")
    private String projectLicense;

    @Parameter(property = "licenseChecker.policyFile")
    private String policyFile;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        getLog().info("license-checker: Phase 0 placeholder, no evaluation performed yet.");
    }
}
