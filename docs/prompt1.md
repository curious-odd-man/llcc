# License Compatibility Checker

## Implementation Design & Build Decisions (v1)

This document captures the technical decisions for implementing the plugin described in
`requirements.md`. It exists alongside `knowledge-packs.md` and `requirements-policy-packs.md`,
which are **explicitly out of scope for v1** (see Section 7).

---

# 1. Scope of v1

v1 implements the **core engine** from `requirements.md` only:

- Dependency discovery (Gradle + Maven, direct + transitive, scopes, exclusions)
- License discovery (manual overrides → SPDX metadata → POM → Gradle metadata → JAR manifest →
  LICENSE/COPYING file scanning). **External providers are stubbed as an extension point but not
  implemented.**
- SPDX identifier + expression support
- User-authored policy YAML (no bundled Knowledge Packs or Policy Packs — the user writes their
  own `licenses.yml` as shown in `requirements.md` §6.4)
- Policy evaluation engine (allow / deny / warn / unknown)
- Reports: console, JSON, XML, Markdown, HTML
- Gradle plugin (`checkLicenses` task) and Maven plugin (`license:check` goal), built and
  released together from day one

Not in v1: Knowledge Packs, bundled Policy Packs, SBOM input, IDE integrations, dependency
recommendations, SARIF, remote/online license providers. See Section 7.

---

# 2. Language & Runtime

- **Language:** Java, for both the Gradle and Maven modules (uniform codebase, one toolchain,
  no Kotlin/Java interop friction).
- **Minimum Java version:** Java 11 (source/target compatibility 11), for maximum compatibility
  with older Gradle/Maven environments. Build itself may use a newer JDK via toolchains, but
  produced bytecode must run on 11.
- **Minimum Gradle version:** TBD during implementation — target the oldest Gradle version that
  supports the Provider API cleanly (suggest Gradle 7.x+); confirm against current Gradle plugin
  portal requirements at implementation time.
- **Minimum Maven version:** Maven 3.6+.

---

# 3. Repository & Module Structure

Single repository, multi-module:

```
license-compatibility-checker/
├── core/                     # build-tool-agnostic engine (no Gradle/Maven API deps)
│   ├── dependency-model      # normalized Dependency/DependencyGraph types
│   ├── license-discovery     # discovery chain, priority resolution, conflict reporting
│   ├── spdx                  # SPDX identifier + expression parsing/normalization
│   ├── policy                # policy YAML model + evaluation engine
│   ├── report                # report generators (console/json/xml/markdown/html)
│   └── config                # shared config model (policy file, overrides, scopes)
├── gradle-plugin/            # depends on core; Gradle Plugin API; `checkLicenses` task
├── maven-plugin/             # depends on core; Maven Plugin API; `license:check` mojo
├── core/src/test             # JUnit 5 unit tests
├── gradle-plugin/src/test    # Gradle TestKit functional tests
├── maven-plugin/src/test     # maven-plugin-testing-harness integration tests
└── docs/
```

**Rule:** `core` must have zero compile-time dependency on Gradle or Maven APIs. Both plugin
modules are thin adapters: resolve dependencies using the native build-tool API, map to `core`'s
`Dependency` model, call the shared engine, hand results to `core`'s report generators, then
translate PASS/WARN/FAIL into a Gradle task failure or Maven `MojoFailureException`.

The root build is Gradle (multi-module), since it needs to build a Maven plugin as an artifact
too — Maven plugin JARs can be built and tested independently but published from the same
release pipeline. (Alternative: root Maven reactor building a Gradle plugin sub-module is more
awkward — Gradle-as-root is the more common, better-tooled pattern for this kind of dual-target
project.)

---

# 4. Key Library Choices

| Concern                 | Choice                                                                                        | Notes                                                                                      |
|-------------------------|-----------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| YAML parsing            | SnakeYAML (or `snakeyaml-engine`)                                                             | Standard, lightweight, widely trusted; used for policy YAML and config files.              |
| JSON report output      | Jackson (`jackson-databind`)                                                                  | Also usable for JSON Schema-style validation of policy files if desired later.             |
| XML report output       | JAXB or plain `javax.xml`/`jakarta.xml` StAX writer                                           | Avoid pulling in a heavy XML binding framework for a simple report; StAX writer is enough. |
| HTML report             | Simple template (String templates or a minimal templating lib, e.g. Mustache/Handlebars-java) | Avoid a heavy web framework; this is a static report file.                                 |
| Markdown report         | Hand-rolled string builder                                                                    | Simple enough not to need a library.                                                       |
| SPDX expression parsing | **Open decision — see Section 5**                                                             |                                                                                            |
| Gradle plugin testing   | Gradle TestKit                                                                                | Functional tests running real (or `--configuration-cache`-aware) builds.                   |
| Maven plugin testing    | `maven-plugin-testing-harness`                                                                | Standard for Mojo unit/integration tests.                                                  |
| Unit testing            | JUnit 5 (+ AssertJ recommended for fluent assertions)                                         |                                                                                            |
| CI                      | GitHub Actions                                                                                | Matrix: JDK 11/17/21 × {Gradle build, Maven build}.                                        |

---

# 5. SPDX Expression Parsing — Decision Needed, Tradeoffs

Not decided by the user yet ("you decide and note tradeoffs"). Two viable paths:

### Option A: `org.spdx:spdx-tools` (or `spdx-java-library`)

- **Pros:** Battle-tested, handles the full SPDX license expression grammar, license list
  updates maintained upstream, less risk of subtle parsing bugs.
- **Cons:** Heavyweight dependency (pulls in its own license list data, larger jar), may be
  overkill for the subset of syntax actually needed (`AND`, `OR`, `WITH`, parentheses), adds a
  transitive dependency surface that a build-time plugin (security-sensitive, "no external
  network access by default" per requirements §14) should scrutinize.

### Option B: Minimal custom parser

- **Pros:** Small, auditable, zero extra dependencies, easy to keep deterministic and offline
  (aligns with §14 Security Requirements: reproducible, deterministic, no network access).
  Only needs to support: single identifiers, `AND`/`OR` combination, `WITH <exception>`,
  parentheses for grouping — which covers every example in `requirements.md` and
  `knowledge-packs.md`.
- **Cons:** Reinventing a parser risks edge-case bugs (e.g. `+` suffix for "or later" versions,
  case sensitivity, `LicenseRef-` custom identifiers); need to explicitly define and test the
  supported grammar.

**Recommendation:** Start with **Option B** (minimal custom parser, ~150–300 LOC + grammar
tests) since v1's needs are narrow and it keeps the dependency footprint small and offline-safe.
Structure it as a `core/spdx` module behind a small interface (`SpdxExpressionParser`) so it can
be swapped for `spdx-tools` later without touching callers, if a fuller grammar becomes
necessary (e.g. when Knowledge Packs are introduced in a future version and start supplying
more exotic expressions).

**Please confirm or override this recommendation before implementation begins.** - Confirm. do option B Minimal custom
parser

---

# 6. Policy Engine Design

- Policy YAML is parsed into an in-memory `Policy` object: `projectLicense`, `allow[]`,
  `deny[]`, `warn[]`, `unknown: <action>`, plus optional `overrides` and `aliases` (aliases as
  shown in `requirements-policy-packs.md` §8 may be honored even though full Policy Packs are
  out of scope — normalizing "Apache License 2.0" → "Apache-2.0" is cheap and useful now).
- Evaluation order per dependency:
    1. Resolve effective license via the discovery chain (§6.2 of `requirements.md`, extended
       per Section 7 below).
    2. Apply manual override if present (always wins, always shown in report).
    3. Match resolved SPDX identifier/expression against `deny` → `warn` → `allow`, in that
       precedence order if a license appears in multiple lists (deny wins, to fail closed).
    4. If unmatched, apply `unknown.action`.
- Result per dependency: `PASS | WARNING | FAIL | UNKNOWN`, each carrying: license, source of
  detection, matched rule, and a human-readable reason string (per requirements §7).
- Engine returns an aggregate `EvaluationResult` (list of per-dependency results + overall
  build status) that both plugin adapters translate into their native failure mechanism.

---

# 7. License Discovery — v1 Chain

Per the user's choice, v1 implements:

1. Manual overrides (`overrides:` block in config)
2. SPDX metadata (if present in POM/Gradle metadata's SPDX fields)
3. Maven POM `<licenses>` block
4. Gradle module metadata license field
5. JAR manifest (`Bundle-License`, etc.)
6. **LICENSE/COPYING file scanning** — extracted from the dependency JAR, matched against a
   small built-in set of well-known license text fingerprints (short-circuit substring match
   similar to the `detection.contains` hints shown in `knowledge-packs.md`, but with a small
   hardcoded set for v1 rather than a full Knowledge Pack)

**Not implemented in v1:** step 7, "external providers (optional)" — stub the interface
(`LicenseDiscoveryProvider`) so it's pluggable later, but ship no implementation, consistent
with §14's "no external network access by default."

If sources disagree, report the conflict per §6.2 (all candidate licenses + their sources shown
in the report, with the highest-priority one used for policy evaluation).

---

# 8. Report Generators

All five formats (console, JSON, XML, Markdown, HTML) are implemented behind a common
`ReportGenerator` interface, one implementation per format, all consuming the same
`EvaluationResult` model. Console is the default and always runs (even when other formats are
also requested) since it drives the build failure / CI log output. File-based formats
(JSON/XML/Markdown/HTML) are written to a configurable output directory
(`build/reports/licenses/` for Gradle, `target/licenses/` for Maven, by convention).

---

# 9. Configuration Surface (v1)

Mirrors `requirements.md` §8, both build tools:

- `projectLicense`
- `policyFile`
- `failOnUnknown`
- `includeScopes` / `excludeScopes`
- `reportFormats`
- `overrides` (inline or referenced from policy file)

Both adapters map their native config DSL/XML into the same `core/config` model object before
invoking the engine, so behavior is identical across Gradle and Maven by construction — this
should be covered by shared "golden" test fixtures run against both adapters.

---

# 10. Testing Strategy

- **Unit tests (core):** JUnit 5, one test class per component (discovery chain, SPDX parser,
  policy engine, each report generator). Aim for table-driven tests over the policy engine's
  precedence rules (allow/deny/warn/unknown interactions).
- **Functional tests (gradle-plugin):** Gradle TestKit, running `checkLicenses` against small
  fixture Gradle projects with known dependency sets (including a local/fake Maven repo of
  fixture "dependency" jars carrying different license metadata, so tests don't hit the
  network).
- **Integration tests (maven-plugin):** `maven-plugin-testing-harness`, same fixture-based
  approach.
- **Shared fixtures:** a small set of fixture dependencies (with POM license blocks, manifest
  entries, LICENSE files, SPDX conflicts, unknown licenses) reused by both plugin test suites to
  guarantee cross-tool parity.
- **CI:** GitHub Actions, matrix over JDK {11, 17, 21}, running `./gradlew build` (which also
  builds/tests `maven-plugin` via a Gradle-invokes-Maven-reactor or a dedicated Maven-native CI
  job — confirm at implementation time which is simpler given the chosen root-build approach in
  Section 3).

---

# 11. Determinism & Security (per requirements §14)

- No network calls anywhere in v1 (no external provider implementation shipped).
- License lookups cached per build invocation (in-memory; on-disk cache optional stretch goal).
- Report output must be stable/sorted (e.g. dependencies listed in consistent order) so
  identical inputs produce byte-identical reports, supporting reproducible builds.

---

# 12. Explicitly Out of Scope for v1 (revisit later)

- Knowledge Packs (`knowledge-packs.md`) — no bundled license fact database; all license
  metadata comes from discovery only.
- Policy Packs (`requirements-policy-packs.md`) — no bundled/versioned/inheritable policies;
  users hand-write one flat policy YAML.
- SBOM input (CycloneDX/SPDX documents as an alternative to dependency resolution).
- IDE integrations.
- Dependency replacement recommendations.
- SARIF report format.
- External/online license metadata providers.
- Policy signing / remote policy updates / policy marketplace.

---

# 13. Open Items Requiring Your Confirmation

1. **SPDX expression parser** (Section 5): custom minimal parser recommended — confirm or
   choose `spdx-tools` instead.
2. **Minimum Gradle/Maven versions**: not specified — recommend deciding based on current
   Gradle Plugin Portal / Maven Central publishing requirements at implementation time.
3. **On-disk license lookup cache**: in-memory only for v1, or also persist across builds?
4. **Project's own license** (for the plugin's own source, since it will presumably dogfood
   itself) — not specified.