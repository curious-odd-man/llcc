package com.github.curiousoddman.llc.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.BasePlugin;
import org.gradle.api.tasks.TaskProvider;

import java.util.List;

/**
 * Registers the {@code licenseChecker} extension and the {@code checkLicenses}
 * task (requirements.md Section 8, Section 6.8; steps.md Phase 11).
 */
public class LicenseCheckerPlugin implements Plugin<Project> {

    @Override
    public void apply(Project project) {
        LicenseCheckerExtension extension = project.getExtensions().create("licenseChecker", LicenseCheckerExtension.class);
        applyConventions(project, extension);

        TaskProvider<CheckLicensesTask> checkLicenses = project.getTasks().register(
                "checkLicenses", CheckLicensesTask.class, task -> {
                    task.setGroup("verification");
                    task.setDescription("Validates dependency licenses against the configured policy.");

                    // Wired as Provider-to-Property, not read eagerly: the task stays lazily
                    // configured, and picks up any conventions/values set on the extension after
                    // this registration block runs too (steps.md Phase 14, incremental build).
                    task.getPolicyFile().set(extension.getPolicyFile());
                    task.getProjectLicense().set(extension.getProjectLicense());
                    task.getFailOnUnknown().set(extension.getFailOnUnknown());
                    task.getIncludeScopes().set(extension.getIncludeScopes());
                    task.getExcludeScopes().set(extension.getExcludeScopes());
                    task.getReportFormats().set(extension.getReportFormats());
                    task.getOutputDirectory().set(extension.getOutputDirectory());
                });

        // Standard "verification task participates in ./gradlew check" wiring, guarded on
        // BasePlugin (which supplies the "check" lifecycle task) rather than assuming any
        // particular language plugin is applied.
        project.getPlugins().withType(BasePlugin.class, plugin ->
                project.getTasks().named("check").configure(check -> check.dependsOn(checkLicenses)));
    }

    private void applyConventions(Project project, LicenseCheckerExtension extension) {
        extension.getFailOnUnknown().convention(false);
        extension.getIncludeScopes().convention(List.of());
        extension.getExcludeScopes().convention(List.of());
        extension.getReportFormats().convention(List.of());

        // Convention only: a project without a licenses.yml at this path must set
        // policyFile explicitly, or the checkLicenses task fails fast (see CheckLicensesTask's
        // javadoc on why that's now a Gradle input-validation error rather than a custom one).
        extension.getPolicyFile().convention(project.getLayout().getProjectDirectory().file("licenses.yml"));
        extension.getOutputDirectory().convention(project.getLayout().getBuildDirectory().dir("reports/license-checker"));
    }
}
