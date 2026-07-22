rootProject.name = "llcc"

include("core")
include("license-checker-gradle-plugin")

// NOTE: "maven-plugin" is intentionally excluded from this Gradle build.
// It is a Maven-native module (pom.xml) so that Mojo annotation processing
// and maven-plugin-testing-harness work the normal Maven way. It is built
// as a separate reactor — see maven-plugin/pom.xml and .github/workflows/ci.yml.
// This mirrors the "Gradle-as-root, Maven-plugin-as-sibling-reactor" decision
// in prompt1.md Section 3 / Section 10.
