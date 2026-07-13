
plugins {
    id("java-gradle-plugin")
}

dependencies {
    implementation(project(":core"))
    testImplementation(project(":core"))
}

gradlePlugin {
    plugins {
        create("licenseCompatibilityChecker") {
            id = "com.github.curious-odd-man.llc.license-checker"
            implementationClass = "com.github.curiousoddman.llc.gradle.LicenseCheckerPlugin"
            displayName = "License Compatibility Checker"
            description = "Validates dependency licenses against a configurable policy."
        }
    }
}

// Gradle TestKit functional tests (prompt1.md Section 10)
val functionalTest by sourceSets.creating

dependencies {
    "functionalTestImplementation"(project(":core"))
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
}

tasks.named("check") {
    dependsOn(functionalTestTask)
}
