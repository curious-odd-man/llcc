package com.github.curiousoddman.llcc.gradle;

import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LicenseCheckerPluginTest {

    @Test
    void appliesConventionsAndRegistersCheckLicensesTask() {
        Project project = ProjectBuilder.builder()
                                        .build();

        project.getPluginManager()
               .apply(LicenseCheckerPlugin.class);

        LicenseCheckerExtension extension = project.getExtensions()
                                                   .getByType(LicenseCheckerExtension.class);
        assertThat(extension.getFailOnUnknown()
                            .get()).isFalse();
        assertThat(extension.getIncludeScopes()
                            .get()).isEmpty();
        assertThat(extension.getExcludeScopes()
                            .get()).isEmpty();
        assertThat(extension.getReportFormats()
                            .get()).isEmpty();
        assertThat(extension.getPolicyFile()
                            .get()
                            .getAsFile()
                            .getName()).isEqualTo("licenses.yml");
        assertThat(extension.getOutputDirectory()
                            .get()
                            .getAsFile()
                            .getPath())
                .contains("build")
                .contains("reports")
                .contains("license-checker");

        Task checkLicenses = project.getTasks()
                                    .findByName("checkLicenses");
        assertThat(checkLicenses).isNotNull();
        assertThat(checkLicenses.getGroup()).isEqualTo("verification");
        assertThat(checkLicenses).isInstanceOf(CheckLicensesTask.class);
    }

    @Test
    void taskPropertiesReflectExtensionValuesSetBeforeTaskIsResolved() {
        Project project = ProjectBuilder.builder()
                                        .build();
        project.getPluginManager()
               .apply(LicenseCheckerPlugin.class);

        LicenseCheckerExtension extension = project.getExtensions()
                                                   .getByType(LicenseCheckerExtension.class);
        extension.getProjectLicense()
                 .set("Apache-2.0");
        extension.getFailOnUnknown()
                 .set(true);
        extension.getIncludeScopes()
                 .set(List.of("runtime"));
        extension.getReportFormats()
                 .set(List.of("json"));

        CheckLicensesTask task = (CheckLicensesTask) project.getTasks()
                                                            .getByName("checkLicenses");

        assertThat(task.getProjectLicense()
                       .get()).isEqualTo("Apache-2.0");
        assertThat(task.getFailOnUnknown()
                       .get()).isTrue();
        assertThat(task.getIncludeScopes()
                       .get()).containsExactly("runtime");
        assertThat(task.getReportFormats()
                       .get()).containsExactly("json");
    }

    @Test
    void checkTaskDependsOnCheckLicensesWhenBasePluginIsApplied() {
        Project project = ProjectBuilder.builder()
                                        .build();
        project.getPluginManager()
               .apply("java");
        project.getPluginManager()
               .apply(LicenseCheckerPlugin.class);

        Task check         = project.getTasks()
                                    .getByName("check");
        Task checkLicenses = project.getTasks()
                                    .getByName("checkLicenses");


        Set<Task> dependencies = (Set<Task>) check.getTaskDependencies()
                                                  .getDependencies(check);
        assertThat(dependencies).contains(checkLicenses);
    }
}
