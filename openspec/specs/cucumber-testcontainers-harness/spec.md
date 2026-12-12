# cucumber-testcontainers-harness Specification

## Purpose

Provide Testcontainers-free **Ephemeral Credential** generation and ArchUnit Testcontainers-isolation enforcement in `:test`, and keep the Testcontainers 2.x PostgreSQL 18 + PostGIS fixture (`PostgisTestContainer`), ArchUnit restriction tests (`IntegrationArchitectureTest`), and Cucumber-JVM 8.x JUnit 6 integration suite exclusively in `:integration` verifying backend behavior against live infrastructure.

## Requirements

### Requirement: Test module provides ephemeral per-run credentials without Testcontainers
The `:test` module SHALL remain free of `org.testcontainers..` dependencies, expose an `EphemeralCredentials` utility generating a fresh random password via `SecureRandom` with zero static password literals, and enforce via `ArchitectureRules` that no module outside `:integration` depends on `org.testcontainers..`.

#### Scenario: EphemeralCredentials generates distinct random passwords without literals
- **GIVEN** two independently generated password values from `EphemeralCredentials` in `:test`
- **WHEN** their generated password values are inspected
- **THEN** both values are non-blank high-entropy strings and differ from one another

#### Scenario: ArchitectureRules forbids Testcontainers outside integration
- **GIVEN** Java classes residing in any module other than `:integration`
- **WHEN** `ArchitectureRules.noTestcontainersOutsideIntegration()` is evaluated
- **THEN** the rule passes only when no class depends on `org.testcontainers..`

### Requirement: Integration module runs only Cucumber 8 scenarios with Testcontainers and ArchUnit restrictions
The `:integration` module SHALL contain exclusively Cucumber-JVM 8.x integration tests (using `:integration`-scoped `PostgisTestContainer` with zero-password **Ephemeral mTLS** via `infra/postgres/pg_hba.conf` and `pg_ident.conf`) and ArchUnit restriction tests (`IntegrationArchitectureTest`), run via a JUnit 6 `@Suite` against `MerkhetApplication`.

#### Scenario: End-to-end health feature and architecture checks pass in integration
- **GIVEN** a reachable Docker daemon running `:integration`'s mTLS-enabled `PostgisTestContainer` PostgreSQL 18 + PostGIS container
- **WHEN** a contributor executes `:integration:check`
- **THEN** `IntegrationArchitectureTest` passes and Cucumber discovers and passes scenarios verifying PostGIS migration application, HTTP `200` healthy and HTTP `503` degraded `GET /api/v1/health` JSON contract responses, and `UP` readiness isolated on the **Internal Management Port**

#### Scenario: Plaintext database connection without client certificate is rejected
- **GIVEN** `:integration`'s `PostgisTestContainer` is running with TLS 1.3 `cert` authentication enforced
- **WHEN** a JDBC connection attempt targets the container with `sslmode=disable`
- **THEN** PostgreSQL rejects the plaintext connection attempt
