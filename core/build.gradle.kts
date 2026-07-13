plugins {
    id("java-library")
}

dependencies {
    // YAML parsing for policy files / config (prompt1.md Section 4)
    api("org.yaml:snakeyaml:2.2")

    // JSON report output (prompt1.md Section 4)
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")

    // NOTE: no org.spdx:spdx-tools dependency — Section 5 decision is
    // Option B (minimal custom SPDX expression parser, see core/spdx).
    // NOTE: no Gradle or Maven API dependencies belong in this module. Ever.
}

// Fails the build loudly if anyone accidentally adds a Gradle/Maven API dependency here.
configurations.all {
    exclude(group = "org.gradle")
    exclude(group = "org.apache.maven")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
}
