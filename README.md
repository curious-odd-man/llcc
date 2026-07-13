# License Compatibility Checker

Gradle and Maven plugin that validates dependency licenses against a
configurable policy. See `docs/requirements.md`, `docs/prompt1.md`,
`docs/steps.md` for product requirements, implementation design, and the
build plan.

## Status

Phase 0 — project skeleton only. No dependency resolution, discovery,
parsing, or policy evaluation logic exists yet.

## Structure

```
license-compatibility-checker/
├── settings.gradle.kts      # Gradle root: includes core, gradle-plugin
├── build.gradle.kts         # Shared Java 11 toolchain / JUnit5 config
├── core/                    # Build-tool-agnostic engine (Gradle module)
├── gradle-plugin/           # Gradle module: applies core, checkLicenses task
├── maven-plugin/            # STANDALONE Maven reactor (own pom.xml) — see below
├── .github/workflows/ci.yml # Two CI jobs: Gradle reactor, Maven reactor
└── docs/                    # Copies of the source requirement documents
```

## Why `maven-plugin` isn't in the Gradle build

Per the implementation design (prompt1.md Section 3), the root build is
Gradle, because it's the more common/better-tooled choice for a dual-target
project. `maven-plugin`, however, needs real Maven Mojo annotation
processing (`maven-plugin-plugin`) and `maven-plugin-testing-harness`, which
expect a native Maven build. So `maven-plugin/` is its own Maven reactor
with its own `pom.xml`, built and tested independently, and published from
the same release pipeline (not the same build invocation).

**Known Phase-0 gap:** `maven-plugin/pom.xml` declares a dependency on
`com.github.curiousoddman.llc:core:0.1.0-SNAPSHOT`, but nothing yet publishes `core` to a
repository the Maven reactor can see. Resolving this (e.g. `core`
publishing to `mavenLocal()` as a pre-step, or a composite/included build)
is deferred to Phase 11 (Plugin Integration) per steps.md — flagged here so
it isn't forgotten.

## Building

```bash
# core + gradle-plugin
./gradlew build

# maven-plugin (separately, until the Phase 11 wiring above is resolved)
cd maven-plugin && mvn verify
```

## Generating the Gradle wrapper

This skeleton does not include wrapper binaries. Generate them locally with
a system Gradle install before first use:

```bash
gradle wrapper --gradle-version 8.8
```
