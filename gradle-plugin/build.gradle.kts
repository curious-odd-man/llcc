plugins {
    id("java-gradle-plugin")
}

dependencies {
    implementation(project(":core"))
    testImplementation(project(":core"))
    // Shared fixture roster / repository builder / golden policy (steps.md Phase 12),
    // for both this module's own tests and Phase 13's TestKit functional tests.
    testImplementation(testFixtures(project(":core")))
}

val functionalTest = sourceSets.create("functionalTest")

configurations[functionalTest.implementationConfigurationName]
    .extendsFrom(configurations.testImplementation.get())

configurations[functionalTest.runtimeOnlyConfigurationName]
    .extendsFrom(configurations.testRuntimeOnly.get())

gradlePlugin {
    testSourceSets(functionalTest)

    plugins {
        create("licenseCompatibilityChecker") {
            id = "com.github.curious-odd-man.llcc"
            implementationClass = "com.github.curiousoddman.llcc.gradle.LicenseCheckerPlugin"
            displayName = "License Compatibility Checker"
            description = "Validates dependency licenses against a configurable policy."
        }
    }
}

// Gradle TestKit functional tests (prompt1.md Section 10)

dependencies {
    "functionalTestImplementation"(project(":core"))
    "functionalTestImplementation"(testFixtures(project(":core")))
    "functionalTestImplementation"(gradleTestKit())
    "functionalTestImplementation"(platform("org.junit:junit-bom:5.10.2"))
    "functionalTestImplementation"("org.junit.jupiter:junit-jupiter")
    "functionalTestImplementation"("org.assertj:assertj-core:3.26.3")
    "functionalTestRuntimeOnly"("org.junit.platform:junit-platform-launcher")
}

val functionalTestTask = tasks.register<Test>("functionalTest") {
    description = "Runs Gradle TestKit functional tests."
    group = "verification"
    testClassesDirs = functionalTest.output.classesDirs
    classpath = functionalTest.runtimeClasspath
    useJUnitPlatform()
    mustRunAfter(tasks.test)
    dependsOn(tasks.pluginUnderTestMetadata)
}

tasks.named("check") {
    dependsOn(functionalTestTask)
}
