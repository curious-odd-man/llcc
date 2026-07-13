# License Compatibility Checker

## Product Requirements Document (PRD)

---

# 1. Overview

License Compatibility Checker is a Gradle and Maven plugin that validates whether a project's dependencies comply with
an organization's licensing policy.

Unlike existing tools that primarily generate license reports or SBOMs, this tool focuses on **policy enforcement**,
**license compatibility evaluation**, and **developer-friendly explanations**.

The plugin should integrate naturally into existing build pipelines and fail builds when licensing policies are
violated.

---

# 2. Problem Statement

Modern software projects often depend on hundreds of third-party libraries.

Although many tools can identify licenses used by dependencies, developers still need to answer questions such as:

- Can this dependency legally be used in our project?
- Does GPL conflict with our Apache-2.0 licensed application?
- Which dependency introduced an incompatible license?
- How can the issue be resolved?

Current solutions often require:

- manual review
- legal expertise
- custom company scripts
- enterprise compliance platforms

This project aims to provide an open-source, lightweight alternative focused on build-time validation.

---

# 3. Goals

## Primary Goals

- Validate dependency licenses during build.
- Detect incompatible licenses.
- Fail builds based on configurable policies.
- Produce actionable error messages.
- Support Gradle and Maven.

## Secondary Goals

- Generate machine-readable reports.
- Integrate with CI/CD.
- Support SPDX license expressions.
- Support SBOM inputs.
- Allow policy customization.

---

# 4. Non-Goals

The project is NOT intended to:

- provide legal advice
- replace enterprise compliance tools
- scan source code for embedded licenses
- generate attribution notices
- detect copyright violations
- audit commercial licensing agreements

---

# 5. Users

## Individual Developers

Need quick feedback during development.

---

## Open Source Maintainers

Need confidence that new dependencies are compatible.

---

## Enterprise Teams

Need automated license enforcement in CI.

---

## Compliance Teams

Need machine-readable reports for further review.

---

# 6. Functional Requirements

## 6.1 Dependency Discovery

The plugin shall:

- resolve all direct dependencies
- resolve transitive dependencies
- distinguish between dependency scopes
- support exclusions

Supported scopes:

- compile
- runtime
- test
- provided
- optional

Configurable inclusion/exclusion.

---

## 6.2 License Discovery

The plugin shall determine licenses using the following priority:

1. Manual overrides
2. SPDX metadata
3. Maven POM
4. Gradle metadata
5. JAR manifest
6. LICENSE/COPYING files
7. External providers (optional)

If multiple sources disagree, the plugin shall report the conflict.

---

## 6.3 Supported License Formats

Must support:

- SPDX identifiers
- SPDX expressions
- custom license names
- multiple licenses
- license exceptions

Examples:

```
MIT
Apache-2.0
GPL-2.0-or-later
MIT OR Apache-2.0
GPL-2.0 WITH Classpath-exception
```

---

## 6.4 Policy Engine

Users define policies.

Example:

```yaml
projectLicense: Apache-2.0

allow:
  - Apache-2.0
  - MIT
  - BSD-2-Clause
  - BSD-3-Clause

deny:
  - GPL-3.0
  - AGPL-3.0

warn:
  - LGPL-3.0

unknown: fail
```

The engine evaluates every dependency.

Result:

- PASS
- WARNING
- FAIL
- UNKNOWN

---

## 6.5 Compatibility Rules

The engine shall support:

- allow lists
- deny lists
- compatibility matrix
- custom rules
- organization-specific policies

Future versions may support:

- conditional compatibility
- dynamic linking rules
- SaaS distribution rules
- commercial license exceptions

---

## 6.6 Overrides

Users may override metadata.

Example:

```yaml
overrides:

  org.foo:legacy-lib:
    license: Apache-2.0

  org.bar:broken-lib:
    ignore: true
```

Overrides should always be visible in reports.

---

## 6.7 Reports

Supported formats:

- console
- JSON
- XML
- Markdown
- HTML

Future:

- SARIF

---

## 6.8 Build Integration

Gradle:

```
./gradlew checkLicenses
```

Maven:

```
mvn license:check
```

The plugin should integrate into:

- check
- verify
- CI pipelines

---

# 7. Error Reporting

Reports should explain:

- offending dependency
- version
- detected license
- source of license information
- violated rule
- dependency path
- suggested remediation

Example:

```
Dependency

foo:bar:1.2.3

License

GPL-3.0

Reason

GPL-3.0 is prohibited by organization policy.

Dependency Path

app
 └── spring
      └── foo

Possible Actions

- upgrade to 2.x
- replace dependency
- add approved override
```

---

# 8. Configuration

Gradle

```kotlin
licenseChecker {

    projectLicense.set("Apache-2.0")

    policyFile.set(file("licenses.yml"))

    failOnUnknown.set(true)

    includeScopes.set(
        listOf("compile", "runtime")
    )

    reportFormats.set(
        listOf("json", "html")
    )
}
```

---

Maven

```xml

<configuration>

    <projectLicense>
        Apache-2.0
    </projectLicense>

    <policyFile>
        licenses.yml
    </policyFile>

</configuration>
```

---

# 9. Outputs

Console

```
✔ commons-lang3          Apache-2.0
✔ jackson-core           Apache-2.0
⚠ sqlite-jdbc            Unknown
✖ foo-lib                GPL-3.0

Build failed

1 incompatible license
1 unknown license
```

---

JSON

```json
{
  "status": "FAILED",
  "violations": [
    {
      "dependency": "foo:bar:1.2",
      "license": "GPL-3.0",
      "reason": "Denied by policy"
    }
  ]
}
```

---

# 10. Architecture

```
            Gradle/Maven

                  │

                  ▼

      Dependency Resolution

                  │

                  ▼

       License Discovery Engine

                  │

                  ▼

         SPDX Normalization

                  │

                  ▼

          Policy Evaluation

                  │

                  ▼

      Reports / Build Failure
```

---

# 11. Extensibility

Support plugins for:

- external license providers
- organization policies
- custom compatibility rules
- report generators
- additional build systems

---

# 12. Future Features

## SBOM Support

Consume:

- CycloneDX
- SPDX

instead of resolving dependencies.

---

## IDE Integration

Provide:

- IntelliJ plugin
- Eclipse plugin
- VS Code extension

Show violations directly in IDE.

---

## Dependency Recommendations

Suggest compatible alternatives.

Example:

```
foo-lib (GPL-3.0)

Suggested replacements

✓ bar-lib (Apache-2.0)

✓ baz-lib (MIT)~~~~
```

---

## License Database

Maintain a curated database containing:

- SPDX mappings
- aliases
- common mistakes
- compatibility metadata

---

## Organization Policies

Provide predefined policies.

Examples:

- Apache Foundation
- Eclipse Foundation
- Linux Foundation
- Company internal policy

---

# 13. Performance Requirements

- Support projects with 2,000+ dependencies.
- Incremental execution where supported.
- Cache license lookups.
- Avoid unnecessary network requests.
- Complete typical builds in under a few seconds after dependency resolution.

---

# 14. Security Requirements

- No external network access by default.
- Optional online metadata providers.
- Reproducible builds.
- Deterministic results.
- Cache integrity validation.

---

# 15. Success Criteria

The project is considered successful if it:

- accurately detects dependency licenses
- correctly evaluates policy rules
- integrates seamlessly with Gradle and Maven
- produces clear, actionable diagnostics
- requires minimal configuration
- is extensible for organization-specific policies
- can be adopted in CI/CD with minimal effort

---

# 16. Guiding Principles

1. **Policy over reporting** — prioritize enforcement rather than inventory.
2. **Explain every decision** — users should understand why a dependency passed or failed.
3. **Standards first** — leverage SPDX and CycloneDX wherever possible.
4. **Deterministic behavior** — identical inputs produce identical results.
5. **Extensible by design** — policies, license sources, and report formats should be pluggable.
6. **Developer-friendly** — clear configuration, useful diagnostics, and fast execution.
7. **Not legal advice** — the tool enforces configurable policies; it does not determine legal obligations.