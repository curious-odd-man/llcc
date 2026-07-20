# Implementation Plan: Knowledge Packs + Policy Packs

Continues `docs/steps.md` (v1, Phases 1–14, complete) as **Phases 15–22**. Source
requirements: `docs/knowledge-packs.md` and `docs/requirements-policy-packs.md`.
Both were explicitly out of scope for v1 (`docs/prompt1.md` §7/§12) — this plan
brings them in.

## Why order matters

Policy Pack rules can reference **facts** (`copyleft: strong`, `family: BSD`)
that come from Knowledge Packs (`knowledge-packs.md` §"Relationship with Policy
Packs"). Knowledge Packs must exist first, or Policy Packs have nothing to
reference and you'd build the rule engine against a schema that doesn't exist
yet. Build order: **Knowledge Packs → Policy Packs → wiring into the existing
engine → distribution → validation/tooling → docs & release.**

---

## Open decision — needs your confirmation before Phase 17

**How do resolved Policy Packs reach the existing evaluator/reports?**

Today `DefaultPolicyEvaluator` takes a flat `Policy` (allow/deny/warn lists,
one reason string baked in by the evaluator itself — e.g. `"GPL-3.0 is
prohibited by organization policy."`). Policy Packs need per-license
**author-supplied** reasons, pack **name/version**, and **inherited-from**
lineage in the report (`requirements-policy-packs.md` §14).

- **Option A — Adapt down.** Flatten a resolved `PolicyPack` into the existing
  `Policy` (allow/deny/warn lists) at load time. *Pros:* almost no changes to
  `DefaultPolicyEvaluator` or the report generators. *Cons:* loses per-rule
  `reason` text and pack lineage — §14's report requirements (policy name,
  version, inherited policy, matched rule, explanation) can't be satisfied.
- **Option B — New decision-source abstraction.** Introduce a
  `PolicyDecisionSource` interface with two implementations — one wrapping the
  existing flat `Policy` (v1 behavior, unchanged), one wrapping a resolved
  `PolicyPack` (carries reason + pack attribution per rule). Evaluator and
  report models are extended to carry optional pack attribution. *Pros:*
  fully satisfies §14; v1 users see zero behavior change. *Cons:* touches
  `DefaultPolicyEvaluator`, `DependencyEvaluationResult`, `ReportEntry`, and
  all five report generators (additively — new optional fields, not
  breaking changes).

**Recommendation: Option B.** §14 is an explicit functional requirement
(policy name/version/inherited policy in every report), and Option A cannot
produce that output. The plan below assumes Option B; flag now if you'd
rather do Option A (faster, weaker reports) instead.

**Decision: Option B**

---

    # Phase 15 — Knowledge Pack model

New module path: `core/src/main/java/com/github/curiousoddman/llc/core/knowledgepack/`

- `KnowledgePack.java` — immutable, builder-style like `Policy.java`. Fields:
  `id`, `version`, `licenses: Map<String, LicenseFact>`, `aliases: Map<String,String>`,
  `expressions: Map<String, ExpressionKind>`, `detection: Map<String, List<String>>`
  (substring hints), `deprecated: Map<String, String>` (old SPDX id → replacement).
- `LicenseFact.java` — per-license factual record: `name`, `spdx`, `aliases`,
  `family`, `osiApproved`, `fsfApproved`, characteristics (`copyleft` enum:
  `none|weak|strong`, `patentGrant: boolean`, `reciprocal`,
  `allowsCommercialUse: boolean`), `obligations: List<String>`,
  `references: Map<String,String>` (`spdx`/`text`/`osi` URLs).
  **Deliberately has no `action`/allow-deny field** — enforce this at the
  type level (no such field exists) so Knowledge Packs structurally cannot
  express decisions, matching `knowledge-packs.md`'s "must not contain"
  list.
- `KnowledgePackLoader.java` (interface) + `YamlKnowledgePackLoader.java` —
  mirrors `YamlPolicyLoader`'s style: `ALLOWED_TOP_LEVEL_KEYS` set
  (`id, version, licenses, aliases, expressions, detection, deprecated`),
  per-field validators, accumulate errors, throw one
  `KnowledgePackValidationException` (new, same shape as
  `PolicyValidationException`) with the full list rather than failing on the
  first error.
- `KnowledgePackLoadException.java` / `KnowledgePackValidationException.java` —
  same two-exception split as the existing `PolicyLoadException` /
  `PolicyValidationException`.

**Tests:** `core/src/test/.../knowledgepack/` — one class per loader concern
(valid pack round-trips, each invalid-shape case produces the right error,
aliases/detection/deprecated all parse), table-driven where possible,
matching the existing `YamlPolicyLoaderTest` style.

---

# Phase 16 — Knowledge Pack registry + built-in pack

- `KnowledgePackRegistry.java` — holds one or more loaded `KnowledgePack`s,
  exposes: `resolveAlias(String rawLabel) -> Optional<String>` (checked
  across all registered packs, first match wins in registration order),
  `factsFor(String spdxId) -> Optional<LicenseFact>`, `detectionHints() ->
  Map<String, List<String>>` (for Phase 7's LICENSE-file scanning to
  eventually consult instead of the v1 hardcoded
  `LicenseTextFingerprints`/`FreeTextLicenseNames` — **do not rip out the v1
  hardcoded set in this phase**, just make the registry available as an
  additional, higher-priority-optional source; removing the hardcoded
  fallback is a separate follow-up once the built-in Knowledge Pack's
  `detection:` coverage is verified equal or better).
- Bundled built-in pack: `core/src/main/resources/knowledge-packs/spdx-core/1.0.0.yml`
  (version in the path, not just the `version:` field inside the YAML — see
  Phase 19 on why). Populate with facts for the same license set Phase 18's
  built-in Policy Packs need: MIT, Apache-2.0, BSD-2-Clause, BSD-3-Clause,
  MPL-2.0, EPL-2.0, LGPL-2.1, LGPL-3.0, GPL-2.0, GPL-3.0, AGPL-3.0. For each:
  name, spdx id, common aliases (reuse/extend the alias sets already implied
  by `requirements-policy-packs.md` §8), family, osiApproved/fsfApproved,
  copyleft classification (none/weak/strong), patentGrant, obligations
  (`include-license`, `include-notice`, `preserve-copyright` etc. per
  license).
- `KnowledgePackRegistry.buildIn()` static factory loads this bundled
  resource via `YamlKnowledgePackLoader` + classpath `getResourceAsStream`.

**Tests:** registry alias resolution across packs, `factsFor` for every
built-in license, a test that just asserts the bundled YAML itself parses
and validates cleanly (catches typos in the resource file at test time, not
first-use time).

---

# Phase 17 — Policy Pack model

New module path: `core/src/main/java/com/github/curiousoddman/llc/core/policypack/`

- `PolicyPack.java` — immutable: `id`, `name`, `version` (int, per
  `requirements-policy-packs.md` §5 example — confirm this is a plain
  integer, not semver-in-the-YAML; semver lives in the *distribution path*,
  see Phase 19), `description`, `extends: Optional<String>` (parent pack id),
  `licenses: Map<String, LicenseRule>`, `unknown: UnknownLicenseAction`
  (reuse the existing enum from `core.policy`), `aliases: Map<String,String>`
  (pack-local aliases, layered on top of whatever Knowledge Pack aliases are
  registered).
- `LicenseRule.java` — `action: Decision` (`ALLOW|WARN|DENY|UNKNOWN` — new
  enum in `policypack`, separate from `core.policy.UnknownLicenseAction`
  since this one applies per-license, not just to the unmatched case) +
  `reason: String` (required — `requirements-policy-packs.md` §7: "Each rule
  should include explanation"; validation should reject a rule with no
  `reason`, since this is the entire point of Policy Packs over a flat
  `licenses.yml`).
- `PolicyPackLoader.java` (interface) + `YamlPolicyPackLoader.java` — same
  loader pattern again. Validates every `licenses` key + `extends` value as
  syntactically valid SPDX via the **existing** `SpdxExpressionParser`
  (reuse `DefaultSpdxExpressionParser`, don't reimplement).
- **Explicitly deferred to a later increment** (flag in code comments, same
  style as `prompt1.md`'s scoping notes): the "advanced policies" `rules:
  - when: {copyleft: strong} action: deny` form from
  `knowledge-packs.md`'s "Relationship with Policy Packs" section. That's
  listed under `requirements-policy-packs.md` §15 "Future Enhancements"
  ("conditional rules"), not the core §5 structure. Phase 17 implements only
  the flat `licenses: {ID: {action, reason}}` form. Note the deferral in
  `PolicyPack`'s javadoc so it's visible to whoever picks this up next.

**Tests:** loader round-trips of the `requirements-policy-packs.md` §5
example verbatim, missing-`reason` rejected, invalid decision type rejected,
invalid SPDX key rejected.

---

# Phase 18 — Policy Pack inheritance + built-in packs

- `PolicyPackResolver.java` — given a `PolicyPack` and a lookup function
  `String id -> Optional<PolicyPack>` (source-agnostic, see Phase 19),
  resolves `extends` chains into a `ResolvedPolicyPack`:
  - Walk parent chain, **parent loaded first, child overrides parent** per
    `requirements-policy-packs.md` §10 (per-license-key merge: a license
    rule in the child replaces the same key from the parent; rules not
    overridden pass through).
  - Detect cycles (`A extends B extends A`) → throw
    `PolicyPackValidationException` naming the full cycle, don't just say
    "circular reference".
  - Detect a missing parent id → same exception type, clear "policy 'x'
    extends unknown policy 'y'" message.
  - Recursive inheritance beyond one hop must work (§10 "recursive
    inheritance allowed").
- `ResolvedPolicyPack.java` — the flattened result: effective `licenses` map
  (each entry keeps a back-reference to **which pack id+version** it
  ultimately came from, for §14 reporting — this is the "inherited policy"
  / "rule that matched" data), effective `aliases`, effective `unknown`
  action, plus `lineage: List<PackIdentity>` (ordered parent-to-child, each
  a simple `{id, version}` pair) for the report header.
- Built-in Policy Packs as bundled resources, one file per pack, mirroring
  the Knowledge Pack path convention from Phase 16:
  `core/src/main/resources/policy-packs/<id>/<version>.yml`. Initial set
  per `requirements-policy-packs.md` §4: `mit`, `apache-2.0`,
  `bsd-2-clause`, `bsd-3-clause`, `mpl-2.0` — write these first; each one's
  `licenses:` map should mirror the example rules in §5 but written out for
  that license's own reasonable defaults (Apache-2.0 pack allows
  Apache/MIT/BSD, warns weak-copyleft, denies strong-copyleft/network-copyleft,
  etc.) with `reason:` text pulled from Phase 16's Knowledge Pack facts
  where possible (e.g. "GPL-3.0 is strong-copyleft; denied by this policy
  because it would require this project's own source to be
  redistributable under GPL-3.0."). Later additions (EPL-2.0, LGPL-2.1,
  LGPL-3.0, GPL-2.0, GPL-3.0, AGPL-3.0) as either standalone project-license
  packs or as `licenses:` entries other packs reference — **do these after**
  the first five ship and the wiring in Phase 20 is proven end-to-end; don't
  block Phase 18 on writing all eleven.
- `PolicyPackRegistry.java` — analogous to `KnowledgePackRegistry`: loads
  bundled packs via classpath, exposes lookup by id (+ optional version;
  default to "latest" bundled version, see Phase 19), and accepts additional
  packs registered from other sources (filesystem, org-published).

**Tests:** table-driven inheritance tests (single-level override, multi-level
recursive, cycle detection, missing-parent detection — one test per
`requirements-policy-packs.md` §13 validation bullet), plus one test per
built-in pack asserting it parses/validates/resolves without error and that
its "obviously right" cases behave as expected (e.g. `mit` pack allows MIT,
`apache-2.0` pack denies GPL-3.0) as a regression net on the bundled YAML
content itself.

---

# Phase 19 — Distribution & versioning

Implements `requirements-policy-packs.md` §3 (independent versioning) and §12
(distribution sources), for **both** Knowledge Packs and Policy Packs (same
mechanism, parameterized by pack type):

- `PackSource.java` — one shared interface for both pack kinds:
  `List<PackIdentity> list(); InputStream open(PackIdentity id);` with
  `PackIdentity = {id, version}`.
- `ClasspathPackSource.java` — scans a resource root
  (`knowledge-packs/` or `policy-packs/`) for `<id>/<version>.yml`, used for
  the bundled built-ins from Phases 16 & 18.
- `FilesystemPackSource.java` — same layout on disk, for organizations
  distributing internal packs as plain files
  (`requirements-policy-packs.md` §11/§12, "organizations should be able to
  publish policy packs" via filesystem).
- **Maven repository / Gradle dependency distribution (§12):** stub the
  extension point only — `PackSource` is the interface a future
  `MavenCoordinatePackSource` would implement (resolve a `groupId:artifactId:version`
  to a jar/classifier containing the pack YAML, extract it). **Do not
  implement pack resolution over the network in this phase** — this mirrors
  the v1 precedent for `LicenseDiscoveryProvider` (`prompt1.md` §7: stub the
  interface, ship no implementation, consistent with the "no external
  network access by default" security requirement). Note this explicitly in
  `PackSource`'s javadoc so it isn't mistaken for an oversight.
- **Git repository distribution:** explicitly listed as "(future)" in
  `requirements-policy-packs.md` §12 itself — skip entirely, no stub needed.
- `PackVersionResolver.java` — given a `PackSource` and an id, without an
  explicit version pins to "latest" using simple semver-ish string
  comparison of the version-shaped directory names (document that this is
  intentionally simple — full semver range resolution is out of scope).

**Tests:** classpath + filesystem sources against small fixture pack sets
(reuse the `core/src/testFixtures` module's existing conventions), "latest"
resolution with 2–3 versions present, missing-pack-id error path.

---

# Phase 20 — Wiring into the existing engine, config, and reports

This is the phase that actually makes Policy Packs *usable*, and where the
Phase-0 decision (Option B) gets implemented:

1. **`PolicyDecisionSource`** (new interface in `core.evaluation`):
   `boolean isAllowed/isDenied/isWarned(String license)`,
   `UnknownLicenseAction unknownAction()`, `Optional<String> resolveAlias(String)`,
   `Map<String,OverrideConfig> overrides()`, plus
   `Optional<RuleAttribution> attributionFor(String license)` (pack id,
   version, which pack in the lineage actually matched, the author's
   `reason` text). Two implementations:
   - `FlatPolicyDecisionSource` wraps the existing `Policy` unchanged —
     `attributionFor` always returns `Optional.empty()`. **v1 behavior is
     byte-for-byte identical**; this is purely an interface extraction.
   - `PolicyPackDecisionSource` wraps a `ResolvedPolicyPack`, returns real
     attribution.
2. **`DefaultPolicyEvaluator`**: change its parameter type from `Policy` to
   `PolicyDecisionSource` (or overload — keep a `Policy`-taking method that
   just wraps it in `FlatPolicyDecisionSource`, so nothing calling the old
   signature breaks). Where it currently builds a reason string itself
   (e.g. `identifier + " is prohibited by organization policy."`), use the
   attribution's `reason` when present, falling back to today's generated
   text when absent (flat-policy path, unchanged output).
3. **`DependencyEvaluationResult`**: add an optional `RuleAttribution`
   field (nullable-safe `Optional`), populated only in the Policy Pack path.
4. **`ReportEntry` / `ReportModel` / `ReportModelFactory`**: thread the
   optional attribution through, additively (new optional fields — no
   existing field removed or renamed, so v1 report consumers/snapshots
   don't break).
5. **All five `*ReportGenerator`s** (console/json/xml/markdown/html): each
   gets a small, format-appropriate addition for
   policy-name/version/inherited-policy/matched-rule/explanation
   (`requirements-policy-packs.md` §14's exact field list) — only rendered
   when attribution is present. Update each generator's existing golden/
   snapshot tests to add a Policy-Pack-driven case alongside the current
   flat-policy case, rather than replacing it.
6. **`core.config`**: extend `LicenseCheckerConfig` with
   `policyPack: Optional<PackReference>` (`{id, version?}`) and
   `knowledgePacks: List<PackReference>` (additional packs beyond the
   built-in), alongside the existing `policyFile`. Validate **mutually
   exclusive** `policyFile` vs `policyPack` at config-build time (or in
   `LicenseCheckEngine.run`, matching where `policyFile` is currently
   required) with a clear `LicenseCheckerConfigurationException` if both or
   neither are set.
7. **`LicenseCheckEngine.run`**: branch on which of `policyFile`/`policyPack`
   is set; build either a `FlatPolicyDecisionSource` (existing path, via
   `YamlPolicyLoader`) or resolve+wrap a `PolicyPackDecisionSource` (new
   path, via `PolicyPackRegistry` + `PolicyPackResolver`, consulting
   `KnowledgePackRegistry.buildIn()` plus any configured extra Knowledge
   Packs for alias resolution). `effectivePolicy`'s `failOnUnknown`
   handling needs an equivalent for `PolicyDecisionSource` (small
   `withUnknownAction`-style wrapper on both implementations).
8. **Gradle/Maven adapters**: add `policyPack` (Gradle `Property<String>` /
   Maven `<policyPack>`) and `knowledgePacks` (list) alongside the existing
   `policyFile` property, mapped into `LicenseCheckerConfig` exactly like
   `projectLicense`/`policyFile` are today (`prompt1.md` §9 pattern —
   `GradleConfigMapper`/`MavenConfigMapper`, both already exist, extend
   both so Gradle/Maven stay identical by construction).

**Tests:** this phase needs the widest coverage since it's pure wiring risk:
- `DefaultPolicyEvaluator` table-driven tests re-run against both decision
  sources (parameterize the existing precedence tests rather than
  duplicating them).
- New `LicenseCheckEngine` tests: policyPack path end-to-end against a
  built-in pack, mutual-exclusion config error, unknown-pack-id error.
- Extend the existing Gradle TestKit / Maven-plugin-testing-harness
  functional tests with one fixture project using `policyPack:
  "apache-2.0"` instead of a hand-written `licenses.yml`, asserting the
  same PASS/WARN/FAIL semantics and (new) that the report shows pack
  name/version.

---

# Phase 21 — Validation tooling

Implements `requirements-policy-packs.md` §13 as a standalone,
independently-invokable check (useful for anyone authoring a custom
org policy pack, not just at plugin-run time):

- `PolicyPackValidator.java` — runs all of §13's checks explicitly (valid
  YAML — already covered by the loader; duplicate rules; invalid SPDX
  identifiers; missing parent policy; circular inheritance; unsupported
  decision types) and returns a structured list of problems rather than
  throwing on the first one, for tooling/IDE-lint use cases distinct from
  the "fail fast" behavior `PolicyPackLoader` uses at engine-run time.
- Optional (nice-to-have, not blocking): a tiny CLI entry point or Gradle
  task (`validatePolicyPack`) that runs this against a pack file/directory
  outside a full dependency-check run, for organizations authoring their
  own packs. Only build this if Phase 20 lands with time to spare — it's
  useful but not required by either requirements doc.

**Tests:** one test per §13 bullet confirming the validator reports it
(distinct from Phase 17/18's loader/resolver tests, which confirm the
*loader* rejects bad input — this phase's tests confirm the *validator*
enumerates *all* problems in one pass rather than stopping at the first).

---

# Phase 22 — Docs & release

- **README.md**: new sections "Using a built-in Policy Pack" and "Knowledge
  Packs" alongside the existing "Writing a policy" section — show the
  `policyPack: "apache-2.0"` one-liner replacing a hand-written
  `licenses.yml`, and explain the facts-vs-decisions split for anyone
  writing a custom org pack that extends a built-in one.
- **docs/steps.md**: append "Phases 15–22 complete" once done, same
  one-paragraph style as the existing file, pointing back to this plan and
  to `knowledge-packs.md`/`requirements-policy-packs.md`.
- New **docs/prompt2.md** (mirroring `prompt1.md`'s role): record the actual
  decisions made here — especially the Phase-0 Option A/B call, the exact
  built-in pack set shipped, and anything deferred (conditional
  `rules:`/`when:` support, Maven-coordinate/Git pack distribution) — so a
  future contributor has the same "what and why" trail v1 left behind.
- **Versioning**: built-in packs ship inside the `core` jar's resources, so
  they version with `core` releases by default; the `<id>/<version>.yml`
  path layout (Phase 16/18/19) is what actually lets a *policy* update ship
  independently later (e.g. a patch release adding `EPL-2.0` support to the
  `apache-2.0` pack as `apache-2.0/1.1.0.yml` without a `core` jar bump),
  once/if pack distribution moves to its own artifact — flag this as a
  deliberate "not yet, but the path layout doesn't block it later" choice
  in `docs/prompt2.md` rather than fully implementing independent
  publishing now.

---

## Summary checklist

- [ ] Phase 15 — Knowledge Pack model + loader
- [ ] Phase 16 — Knowledge Pack registry + bundled `spdx-core` pack
- [ ] Phase 17 — Policy Pack model + loader
- [ ] Phase 18 — Policy Pack inheritance + 5 bundled packs (MIT, Apache-2.0, BSD-2/3-Clause, MPL-2.0)
- [ ] Phase 19 — Pack distribution (classpath, filesystem; Maven-coordinate stubbed, Git skipped) + versioning
- [ ] Phase 20 — Wire into `LicenseCheckEngine`/evaluator/reports/config/Gradle/Maven (Option B)
- [ ] Phase 21 — Standalone Policy Pack validator
- [ ] Phase 22 — README, `steps.md`, new `prompt2.md`, versioning notes
