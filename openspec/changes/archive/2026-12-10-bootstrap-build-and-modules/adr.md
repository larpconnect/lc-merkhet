# ADR Review Manifest

- Status: completed
- Review date: 2026-12-10

## Review Summary

ADR review completed for `bootstrap-build-and-modules` against `design.md`. Five durable architectural decisions were identified and recorded as individual MADR-minimal files under `../../../adr/` (three `Accepted` based on confirmed repository decisions; two `Proposed` awaiting review sign-off).

## In-Force ADRs Reviewed

- None - the repository `adr/` directory did not exist prior to this change and contained no in-force ADRs.

## New Durable ADRs Created

- [ADR-0001](../../../adr/0001-explicit-spring-module-configuration.md) (`Accepted`): Spring Boot 4 stack and one explicit public **Module Configuration** per library module imported strictly by `:app`.
- [ADR-0002](../../../adr/0002-multi-module-gradle-dag-layout.md) (`Accepted`): Twelve-module acyclic Gradle layout with **Package-to-Module Parity**.
- [ADR-0003](../../../adr/0003-centralize-versions-in-catalog-and-platforms.md) (`Accepted`): Single **Version Catalog** (`gradle/libs.versions.toml`) feeding `build-logic`, `:parent`, and local `:bom` **Java Platform** modules.
- [ADR-0004](../../../adr/0004-jspecify-and-nullaway-default-nullability.md) (`Proposed`): JSpecify **Null-Marked** package contracts enforced at compile time via Error Prone and NullAway.
- [ADR-0005](../../../adr/0005-archunit-junit6-and-isolation-enforcement.md) (`Proposed`): Native `archunit-junit6` structural enforcement and conservative **Pure Factory Isolation** vs. review-backed **IOSP-Lite** boundary.
