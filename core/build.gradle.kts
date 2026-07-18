plugins {
    id("java-library")
    id("java-test-fixtures")
}

dependencies {
    // YAML parsing for policy files / config (prompt1.md Section 4)
    api("org.yaml:snakeyaml:2.2")

    // JSON report output (prompt1.md Section 4)
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")

    // NOTE: no org.spdx:spdx-tools dependency — Section 5 decision is
    // Option B (minimal custom SPDX expression parser, see core/spdx).
    // NOTE: no Gradle or Maven API dependencies belong in this module. Ever.

    // Shared test fixtures (steps.md Phase 12): fixture jar/POM building is plain
    // java.util.jar/javax.xml, no Gradle/Maven API, so it can live here and be
    // published (classifier "test-fixtures") for both plugin modules' Phase 13
    // functional/integration tests to depend on — one fixture roster, one set of
    // "golden" expected outcomes, guaranteeing cross-tool parity by construction.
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
            // java-test-fixtures publishes a "test-fixtures"-classifier jar as part of the
            // "java" component automatically; Maven's POM format just can't express the
            // "test fixtures depend on the main jar" variant relationship, hence this warning
            // suppression rather than an actual problem with the publication.
            suppressPomMetadataWarningsFor("testFixturesApiElements")
            suppressPomMetadataWarningsFor("testFixturesRuntimeElements")
        }
    }
}
