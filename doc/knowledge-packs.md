# Knowledge Packs

## Overview

A **Knowledge Pack** contains **factual metadata** about software licenses.

It does **not** define whether a license is allowed, denied, or compatible with another license. Those decisions belong
to **Policy Packs**.

The purpose of a Knowledge Pack is to provide standardized, reusable information that can be shared across all policies.

---

# Responsibilities

A Knowledge Pack may contain:

- SPDX identifiers
- License names
- Aliases and alternative names
- License family
- License metadata
- SPDX expression definitions
- Detection hints
- Deprecation mappings
- Reference URLs
- Informational obligations
- License characteristics

A Knowledge Pack must **not** contain:

- Allow/Deny decisions
- Compatibility matrices
- Organization-specific policies
- Legal interpretations

---

# Example Structure

```yaml
id: spdx-core

version: 1.0.0

licenses:

  Apache-2.0:

    name: Apache License 2.0

    spdx: Apache-2.0

    aliases:
      - Apache License Version 2.0
      - Apache 2

    family: Apache

    osiApproved: true

    url: https://spdx.org/licenses/Apache-2.0.html
```

---

# Supported Data

## License Metadata

```yaml
licenses:

  MIT:

    name: MIT License

    spdx: MIT

    osiApproved: true

    fsfApproved: true
```

---

## Aliases

```yaml
aliases:

  Apache License Version 2.0: Apache-2.0

  Apache License 2: Apache-2.0

  Apache 2: Apache-2.0
```

Used to normalize inconsistent license names found in dependency metadata.

---

## SPDX Expressions

```yaml
expressions:

  GPL-2.0 WITH Classpath-exception:

    kind: exception

  MIT OR Apache-2.0:

    kind: or
```

---

## License Family

```yaml
licenses:

  BSD-2-Clause:

    family: BSD

  BSD-3-Clause:

    family: BSD
```

Useful for grouping related licenses.

---

## Characteristics

```yaml
licenses:

  Apache-2.0:

    copyleft: none

    patentGrant: true

    reciprocal: none

    allowsCommercialUse: true
```

Characteristics describe factual properties of a license and can be referenced by Policy Packs.

---

## Obligations

```yaml
licenses:

  Apache-2.0:

    obligations:

      - include-license
      - include-notice
      - preserve-copyright
```

These are informational and do not imply policy decisions.

---

## Detection Hints

```yaml
detection:

  MIT:

    contains:

      - Permission is hereby granted

  Apache-2.0:

    contains:

      - Licensed under the Apache License, Version 2.0
```

Can assist license detection when metadata is incomplete.

---

## Deprecation Mapping

```yaml
deprecated:

  GPL-2.0:

    replacement: GPL-2.0-only
```

Allows normalization of legacy SPDX identifiers.

---

## Reference Links

```yaml
licenses:

  Apache-2.0:

    references:

      spdx: https://spdx.org/licenses/Apache-2.0.html

      text: https://www.apache.org/licenses/LICENSE-2.0.txt

      osi: https://opensource.org/license/apache-2-0
```

---

# Relationship with Policy Packs

Knowledge Packs provide **facts**.

Policy Packs provide **decisions**.

Example:

Knowledge Pack

```yaml
Apache-2.0:

  copyleft: none

  patentGrant: true
```

Policy Pack

```yaml
licenses:

  Apache-2.0:

    action: allow

  GPL-3.0:

    action: deny
```

Or, in more advanced policies:

```yaml
rules:

  - when:
      copyleft: strong
    action: deny

  - when:
      copyleft: none
    action: allow
```

---

# Architecture

```
                License Checker
                       │
        ┌──────────────┴──────────────┐
        │                             │
        ▼                             ▼
 Knowledge Pack                 Policy Pack
 (facts)                        (decisions)
        │                             │
        └──────────────┬──────────────┘
                       ▼
                Evaluation Engine
```

---

# Benefits

- Separates factual license metadata from organizational policy.
- Enables community-maintained knowledge that can be reused across projects.
- Keeps Policy Packs concise and focused on organizational decisions.
- Simplifies adding support for new licenses without modifying existing policies.
- Reduces duplication across multiple Policy Packs.
- Makes the evaluation engine data-driven and easier to maintain.