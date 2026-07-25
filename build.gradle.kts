plugins {
    id("java")
    id("signing")
    id("com.vanniktech.maven.publish") version "0.37.0" apply false
}

allprojects {
    group = "com.github.curious-odd-man.llcc"
    version = "1.0.0"

    repositories {
        mavenCentral()
    }
}

subprojects {
    apply(plugin = "java")
    apply(plugin = "signing")
    apply(plugin = "com.vanniktech.maven.publish")

    java {
        toolchain {
            // Build machinery may use a newer JDK; produced bytecode targets 11.
            languageVersion.set(JavaLanguageVersion.of(17))
        }
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    signing {
        useGpgCmd()
        setRequired {
            gradle.taskGraph.allTasks.any {
                it.name.startsWith("publish")
                        && !it.name.contains("MavenLocal")
            }
        }
    }

    tasks.withType<JavaCompile> {
        options.release.set(11)
    }

    dependencies {
        testImplementation(gradleTestKit())
        testImplementation(gradleApi())
        "testImplementation"(platform("org.junit:junit-bom:5.10.2"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testImplementation"("org.assertj:assertj-core:3.26.3")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }

    extensions.configure<com.vanniktech.maven.publish.MavenPublishBaseExtension> {
        publishToMavenCentral(automaticRelease = true)

        coordinates(project.group.toString(), project.name, project.version.toString())

        pom {
            name.set(project.name)
            description.set(
                when (project.name) {
                    "core" ->
                        "License Compatibility Checker core library"

                    "license-checker-gradle-plugin" ->
                        "License Compatibility Checker Gradle Plugin"

                    else ->
                        project.name
                }
            )

            url.set("https://github.com/curious-odd-man/llcc")

            licenses {
                license {
                    name.set("Apache License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                }
            }

            developers {
                developer {
                    name.set("Vladislavs Varslavans")
                    email.set("vlad.varslavans@gmail.com")
                    organization.set("GitHub")
                    organizationUrl.set("https://github.com/")
                }
            }

            scm {
                connection.set("scm:git:git://github.com/curious-odd-man/llcc.git")
                developerConnection.set("scm:git:ssh://github.com/curious-odd-man/llcc.git")
                url.set("https://github.com/curious-odd-man/llcc")
            }
        }
    }
}
