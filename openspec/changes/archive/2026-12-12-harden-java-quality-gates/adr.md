# ADR Review Manifest

- Status: completed
- Review date: 2026-12-12

## Review Summary

ADR review completed for `harden-java-quality-gates`. All existing repository ADRs (`ADR-0001` through `ADR-0010`) were inspected; none are superseded and no in-force ADR is modified or superseded by this change. One new durable ADR (`ADR-0011`) was created under `adr/` to capture the isolated Gradle source-set boundary for generated Java compilation under `-Xlint:all -Werror`.

## In-Force ADRs Reviewed

- [ADR-0001: Explicit Spring Module Configuration](../../../adr/0001-explicit-spring-module-configuration.md) — Accepted; aligned with adapting the `@Singleton` Checkstyle ban to direct scoping into each module's **Module Configuration**.
- [ADR-0002: Multi-Module Gradle DAG Layout](../../../adr/0002-multi-module-gradle-dag-layout.md) — Accepted; preserved unchanged (`:api` keeps generated classes inside `:api` without adding a thirteenth module).
- [ADR-0003: Centralize Versions in Catalog and Platforms](../../../adr/0003-centralize-versions-in-catalog-and-platforms.md) — Accepted; all quality tool versions remain centralized in `gradle/libs.versions.toml` at their latest pinned releases.

*(Aligned `Proposed` ADRs also reviewed as context without modification: `ADR-0004` through `ADR-0010`, notably [ADR-0004](../../../adr/0004-jspecify-and-nullaway-default-nullability.md) and [ADR-0006](../../../adr/0006-java-openapi-server-codegen.md).)*

## New Durable ADRs Created

- [ADR-0011: Isolate Generated Java Sources Into a Dedicated Gradle Source Set](../../../adr/0011-isolate-generated-java-compilation.md) — Proposed; establishes the `generated` Gradle source-set isolation boundary in `:api` so handwritten Java compiles strictly with `-Xlint:all -Werror` while generated **Contract-First API** sources compile cleanly without weakening handwritten compiler checks.
