# ADR Review Manifest

- Status: completed
- Review date: 2026-12-10

## Review Summary

ADR review completed for `walking-skeleton-app` against `design.md`. All five existing files under `../../../adr/` were inspected (no `Supersedes` links exist; none require supersession). Three new single-decision MADR-minimal ADRs were created as `Proposed` awaiting review sign-off.

## In-Force ADRs Reviewed

- [ADR-0001](../../../adr/0001-explicit-spring-module-configuration.md) (`Accepted`): Spring Boot 4 with one explicit public **Module Configuration** class per library module imported strictly by `:app`.
- [ADR-0002](../../../adr/0002-multi-module-gradle-dag-layout.md) (`Accepted`): Twelve-module acyclic Gradle layout with **Package-to-Module Parity**.
- [ADR-0003](../../../adr/0003-centralize-versions-in-catalog-and-platforms.md) (`Accepted`): Single **Version Catalog** (`gradle/libs.versions.toml`) feeding `build-logic` and `:parent`, with `:bom` constraining local **Java Platform** module consumers.

### Prior Proposed ADRs Noted (Not Yet In Force)

- [ADR-0004](../../../adr/0004-jspecify-and-nullaway-default-nullability.md) (`Proposed`): JSpecify **Null-Marked** package contracts enforced via Error Prone and NullAway.
- [ADR-0005](../../../adr/0005-archunit-junit6-and-isolation-enforcement.md) (`Proposed`): `archunit-junit6` structural checks and conservative **Pure Factory Isolation** alongside review-backed **IOSP-Lite**.

## New Durable ADRs Created

- [ADR-0006](../../../adr/0006-java-openapi-server-codegen.md) (`Proposed`): Generate Spring Boot 4 / Jackson 3 Java server contracts in `:api` via `org.openapi.generator`.
- [ADR-0007](../../../adr/0007-typescript-openapi-client-codegen.md) (`Proposed`): Generate frontend OpenAPI 3.1 TypeScript declarations via `openapi-typescript` paired with `openapi-fetch`.
- [ADR-0008](../../../adr/0008-cucumber-junit6-and-testcontainers-harness.md) (`Proposed`): Run Cucumber-JVM `8.x` on JUnit 6 with Testcontainers `2.x` exclusively in `:integration` using **Ephemeral Credential** auth from `:test`.
