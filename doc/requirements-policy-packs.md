# License Compatibility Checker

# Policy Packs Requirements

---

# 1. Overview

Policy Packs provide curated licensing policies that can be consumed by the License Compatibility Checker.

A Policy Pack defines:

- supported project license(s)
- dependency license classifications
- compatibility decisions
- explanatory messages
- organization-specific overrides

The policy engine itself remains generic and contains no hardcoded licensing rules.

---

# 2. Goals

Policy Packs should:

- eliminate the need for users to create policies from scratch
- provide sensible defaults for common project licenses
- remain completely data-driven
- be versioned independently of the core plugin
- be easy to extend and customize

---

# 3. Design Principles

## Data over Code

Compatibility rules should live in YAML files rather than Java/Kotlin code.

---

## Explain Every Decision

Each compatibility decision should include a human-readable explanation.

---

## Versioned

Policy Packs should be independently versioned.

Example:

```
license-policies

1.0.0
1.1.0
2.0.0
```

This allows policy updates without requiring plugin updates.

---

## Extensible

Organizations should be able to provide their own policy packs.

---

# 4. Built-in Policy Packs

The project should initially include policies for commonly used project licenses.

Recommended initial set:

- MIT
- Apache-2.0
- BSD-2-Clause
- BSD-3-Clause
- MPL-2.0

Later additions:

- EPL-2.0
- LGPL-2.1
- LGPL-3.0
- GPL-2.0
- GPL-3.0
- AGPL-3.0

---

# 5. Policy Structure

Example

```yaml
id: apache-2.0

name: Apache License 2.0

version: 1

description: Default compatibility policy for Apache-2.0 projects.

licenses:

  Apache-2.0:
    action: allow

  MIT:
    action: allow

  BSD-2-Clause:
    action: allow

  BSD-3-Clause:
    action: allow

  LGPL-3.0:
    action: warn

  GPL-3.0:
    action: deny

  AGPL-3.0:
    action: deny
```

---

# 6. Decision Types

Supported decisions:

```
allow
warn
deny
unknown
```

Meaning:

| Decision | Build                 |
|----------|-----------------------|
| allow    | Continue              |
| warn     | Continue with warning |
| deny     | Fail                  |
| unknown  | Configurable          |

---

# 7. Decision Metadata

Each rule should include explanation.

Example

```yaml
MIT:

  action: allow

  reason: >
    MIT is classified as compatible by this policy.
```

Example

```yaml
GPL-3.0:

  action: deny

  reason: >
    GPL-3.0 is prohibited by this policy because
    distribution requirements conflict with
    organization guidelines.
```

The plugin should display these explanations.

---

# 8. SPDX Support

Policies should use SPDX identifiers whenever possible.

Aliases may also be defined.

Example

```yaml
aliases:

  Apache License 2.0: Apache-2.0

  Apache 2: Apache-2.0

  Apache Software License 2.0: Apache-2.0
```

---

# 9. Unknown Licenses

Policy should define behavior.

Example

```yaml
unknown:

  action: warn
```

Possible actions

```
allow
warn
deny
```

---

# 10. Policy Inheritance

Policies may extend another policy.

Example

```yaml
extends: apache-2.0

licenses:

  EPL-2.0:

    action: deny
```

Inheritance rules

- parent loaded first
- child overrides parent
- recursive inheritance allowed
- circular references rejected

---

# 11. Organization Policies

Organizations should be able to publish policy packs.

Example

```
company-policy

extends: apache-2.0

licenses:

  LGPL-3.0:
    action: deny

  Internal-Approved:
    action: allow
```

---

# 12. Distribution

Policy Packs should be loadable from

- bundled resources
- filesystem
- Maven repository
- Gradle dependency
- Git repository (future)

---

# 13. Validation

Policy Packs should be validated before use.

Checks include

- valid YAML
- duplicate rules
- invalid SPDX identifiers
- missing parent policy
- circular inheritance
- unsupported decision types

Invalid policies should fail fast.

---

# 14. Reporting

Reports should include

- policy name
- policy version
- inherited policy
- rule that matched
- explanation

Example

```
Dependency

foo:bar:1.0

Detected License

GPL-3.0

Policy

apache-2.0

Decision

DENY

Reason

GPL-3.0 is denied by the selected policy.
```

---

# 15. Future Enhancements

Possible future capabilities:

- conditional rules
- scope-specific rules
- runtime vs compile rules
- static vs dynamic linking
- distribution model
- commercial license exceptions
- policy signing
- remote policy updates
- policy marketplace