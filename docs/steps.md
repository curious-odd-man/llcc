# Incremental Implementation Plan

## Phase 0 -- Project Skeleton

-   Create multi-module repository.
-   Add `core`, `gradle-plugin`, `maven-plugin`.
-   Configure Java 11, CI, testing.

## Phase 1 -- Shared Domain Model

-   Dependency model.
-   License model.
-   Evaluation result model.
-   Configuration model.

## Phase 2 -- SPDX Module

-   Implement tokenizer.
-   Parse identifiers, `AND`, `OR`, `WITH`, parentheses.
-   Unit tests.

## Phase 3 -- Policy Model

-   YAML loader.
-   Validation.
-   In-memory policy objects.

## Phase 4 -- Policy Evaluation

-   Implement allow/deny/warn/unknown.
-   Rule precedence.
-   Aggregate results.

## Phase 5 -- Dependency Resolution API

-   Define build-tool-independent resolver interfaces.
-   Stub adapters.

## Phase 6 -- Gradle Adapter

-   Resolve dependency graph.
-   Map into core model.

## Phase 7 -- Maven Adapter

-   Resolve dependency graph.
-   Map into core model.

## Phase 8 -- License Discovery

Implement independently: 1. Manual overrides. 2. SPDX metadata. 3. Maven
POM. 4. Gradle metadata. 5. JAR manifest. 6. LICENSE/COPYING scanning.
7. Conflict resolution.

## Phase 9 -- Reporting Model

-   Stable report DTOs.
-   Sorting and deterministic output.

## Phase 10 -- Report Generators

Separate tasks: - Console - JSON - XML - Markdown - HTML

## Phase 11 -- Plugin Integration

Gradle: - Extension - Task - Failure handling

Maven: - Mojo - Configuration - Failure handling

## Phase 12 -- Test Fixtures

-   Fake repository.
-   Fixture jars.
-   Shared golden outputs.

## Phase 13 -- Functional Tests

-   Core
-   Gradle TestKit
-   Maven integration
-   Cross-tool parity

## Phase 14 -- Polish

-   Performance
-   Deterministic output
-   Documentation
