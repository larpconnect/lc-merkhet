# ADR Review Manifest

- Status: completed
- Review date: 2026-12-11

## Review Summary

ADR review completed for `compose-runtime-and-e2e` against `design.md`. All eight existing files under `../../../adr/` were checked (no `Supersedes` fields present; no accepted ADR requires supersession). Two new single-decision MADR-minimal ADRs were recorded as `Proposed` awaiting review sign-off.

## In-Force ADRs Reviewed

- [ADR-0001](../../../adr/0001-explicit-spring-module-configuration.md) (`Accepted`): Spring Boot 4 with one explicit public **Module Configuration** class per library module imported strictly by `:app`.
- [ADR-0002](../../../adr/0002-multi-module-gradle-dag-layout.md) (`Accepted`): Twelve-module acyclic Gradle layout with **Package-to-Module Parity**.
- [ADR-0003](../../../adr/0003-centralize-versions-in-catalog-and-platforms.md) (`Accepted`): Single **Version Catalog** feeding `build-logic`, `:parent`, and local `:bom` **Java Platform** modules.

### Prior Proposed ADRs Noted (Not Yet In Force)

- [ADR-0004](../../../adr/0004-jspecify-and-nullaway-default-nullability.md) (`Proposed`): JSpecify **Null-Marked** package contracts enforced via Error Prone and NullAway.
- [ADR-0005](../../../adr/0005-archunit-junit6-and-isolation-enforcement.md) (`Proposed`): `archunit-junit6` structural checks and conservative **Pure Factory Isolation** alongside review-backed **IOSP-Lite**.
- [ADR-0006](../../../adr/0006-java-openapi-server-codegen.md) (`Proposed`): Generate Spring Boot 4 / Jackson 3 Java server contracts in `:api` via `org.openapi.generator`.
- [ADR-0007](../../../adr/0007-typescript-openapi-client-codegen.md) (`Proposed`): Generate frontend OpenAPI 3.1 TypeScript declarations via `openapi-typescript` paired with `openapi-fetch`.
- [ADR-0008](../../../adr/0008-cucumber-junit6-and-testcontainers-harness.md) (`Proposed`): Run Cucumber-JVM 8 on JUnit 6 with Testcontainers 2 exclusively in `:integration` (its mTLS follow-up is fulfilled by `ADR-0009`).

## New Durable ADRs Created

- [ADR-0009](../../../adr/0009-ephemeral-mtls-for-postgresql-connections.md) (`Proposed`): Authenticate PostgreSQL 18 connections via runtime-generated TLS 1.3 **Ephemeral mTLS** and native `pgjdbc` `sslmode=verify-full` with PKCS#8 DER client keys.
- [ADR-0010](../../../adr/0010-nginx-unprivileged-for-web-static.md) (`Proposed`): Use official `nginx/nginx-unprivileged:1.30-alpine` for the read-only non-root **Static Web Tier** behind HAProxy.
