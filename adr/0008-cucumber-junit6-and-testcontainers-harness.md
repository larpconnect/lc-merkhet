# ADR-0008: Run Cucumber-JVM 8 on JUnit 6 with Testcontainers 2 Exclusively in :integration

- Status: Proposed
- Date: 2026-12-10

## Context and Problem Statement

`AGENTS.md` restricts `:integration` to only (1) Cucumber integration tests (usually involving Testcontainers) and (2) ArchUnit restriction tests, and forbids using Testcontainers outside `:integration`. Meanwhile, **Merkhet** already targets JUnit Platform `6.1.3` and forbids checked-in passwords or secrets even in tests. Legacy Cucumber 7 targets JUnit Platform 1.x (incompatible with JUnit 6), and we need a standard harness shape that keeps Testcontainers strictly inside `:integration` while keeping `:test` Testcontainers-free.

## Considered Options

- Standard OpenSpec Markdown delta specs paired with executable `.feature` files in `:integration` executed by Cucumber-JVM `8.x` (`cucumber-java`, `cucumber-spring`, `cucumber-junit-platform-engine`) via a JUnit 6 `@Suite` runner alongside `IntegrationArchitectureTest`, with Testcontainers `2.x` dependencies and `PostgisTestContainer` living exclusively in `:integration` and provisioned with runtime `SecureRandom` **Ephemeral Credential** values from `:test` (to be upgraded to ephemeral mTLS in `compose-runtime-and-e2e`), while `:test` enforces `noTestcontainersOutsideIntegration()` via ArchUnit
- Adopting opt-in `spec-as-source` fenced-Gherkin extraction using a custom Gradle extractor or a separate `cucumber-js` suite
- Placing shared Testcontainers helpers inside `:test` or running Testcontainers directly inside unit-test suites of `:persistence` and `:app`

## Decision Outcome

Chosen option: "Standard OpenSpec Markdown delta specs paired with executable `.feature` files in `:integration` executed by Cucumber-JVM `8.x` (`cucumber-java`, `cucumber-spring`, `cucumber-junit-platform-engine`) via a JUnit 6 `@Suite` runner alongside `IntegrationArchitectureTest`, with Testcontainers `2.x` dependencies and `PostgisTestContainer` living exclusively in `:integration` and provisioned with runtime `SecureRandom` **Ephemeral Credential** values from `:test` (to be upgraded to ephemeral mTLS in `compose-runtime-and-e2e`), while `:test` enforces `noTestcontainersOutsideIntegration()` via ArchUnit", because it keeps Cucumber natively aligned with JUnit 6, isolates Testcontainers strictly to `:integration`, keeps `:test` and all Layer 1 modules Docker-free, satisfies zero-committed-secrets, and avoids maintaining a custom Markdown-to-`.feature` extractor.

### Consequences

- Good, because `:test` and all fast Layer 1 unit tests across `:domain`, `:api`, `:persistence`, and `:app` stay completely free of Testcontainers and Docker (enforced by ArchUnit), while `:integration:check` exercises the booted Spring Boot 4 application against real PostgreSQL 18 + PostGIS and runs `IntegrationArchitectureTest`.
- Good, because `cucumber-junit-platform-engine` `8.x` runs directly under Gradle's `useJUnitPlatform()` with no JUnit 4/5 engine conflicts.
- Bad, because executing `:integration:check` (and aggregate `./gradlew check build`) requires a reachable Docker daemon.
- Bad, because OpenSpec delta specs under `openspec/` and `.feature` files under `:integration/src/test/resources/features/` are kept synchronized by convention and review rather than automated extraction.
- Follow-up: Upgrade `PostgisTestContainer` in `:integration` from **Ephemeral Credential** password auth to ephemeral runtime-generated mTLS certificates via Spring Boot SSL Bundles when `compose-runtime-and-e2e` lands; confirm acceptance during review of `walking-skeleton-app`.
