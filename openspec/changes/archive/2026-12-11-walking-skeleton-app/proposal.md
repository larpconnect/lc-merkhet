## Why

The twelve-module **Merkhet** Gradle build is now in place, but it contains only empty Spring configuration placeholders and stub frontend scripts with no executable HTTP service, database migration, OpenAPI contract, or browser UI. Building the **`walking-skeleton-app`** vertical slice now proves **Contract-First API** generation from `:api` into both Spring Boot 4 and SolidJS, verifies Flyway + PostGIS connectivity via a live `SELECT 1` database check, and establishes the Layer 2 Cucumber + Testcontainers harness before containerizing the full stack in `compose-runtime-and-e2e`.

## What Changes

- Author the initial OpenAPI 3.1 contract (`api/src/main/resources/openapi/openapi.yaml`) defining a public `GET /api/v1/health` JSON endpoint returning `{ "service": "LarpSync", "status": "ok" | "degraded", "serverTime": "<ISO-8601 UTC>" }` (`200 OK` when healthy, `503 Service Unavailable` when degraded) without exposing internal database topology or version details.
- Wire OpenAPI validation and Java server interface/model code generation in `:api` into `org.larpconnect.merkhet.api.generated.*` (targeting Spring Boot 4 and Jackson 3) while keeping generated outputs under `build/generated` excluded from handwritten lint and coverage gates.
- Add pure-Java **Domain Port** interfaces in `:domain` (`DatabaseHealthCheck` and `PostGisReadinessCheck`) so `:app` never couples directly to JDBC internals.
- Add the initial Flyway migration `V1__enable_postgis.sql` (`CREATE EXTENSION IF NOT EXISTS postgis;`), strict migration validation, a JDBC `SELECT 1` implementation of `DatabaseHealthCheck`, and a PostGIS extension probe implementing `PostGisReadinessCheck` in `:persistence`, wired through its single public **Module Configuration** class.
- Turn `:app` into a runnable Spring Boot 4.2 executable service (`MerkhetApplication` with narrowed scanning rooted strictly in `:app` and explicit `@Import` of the **Module Composition Root**), enabling **Virtual Threads**, 12-factor datasource environment variables with zero default passwords, a controller implementing the generated `HealthApi` contract, request correlation ID handling (`X-Request-Id`), structured JSON console logging via Logback with token/secret scrubbing, and an **Internal Management Port** serving Spring Actuator **Liveness Probe** and **Readiness Probe** endpoints (including database and PostGIS health) isolated from the public HTTP port.
- Replace the placeholder `:frontend` package with a minimal SolidJS + Vite + TypeScript application that generates TypeScript contract types (`frontend/src/generated/api.d.ts`) from `api/src/main/resources/openapi/openapi.yaml`, calls same-origin `GET /api/v1/health` via a typed fetch client, displays the **LarpSync** health status, UTC server timestamp, loading, error, and refresh states, proxies `/api` to the local backend during development, and runs real frozen-lockfile install, `generate:api`, `lint`, `typecheck`, `test` (Vitest), and `build` steps from Gradle.
- Ignore `frontend/src/generated/` in `.gitignore` so generated TypeScript contract types remain untracked build outputs.
- Add `EphemeralCredentials` (`SecureRandom`) and `ArchitectureRules.noTestcontainersOutsideIntegration()` in `:test`, keep Testcontainers 2.x PostgreSQL 18 + PostGIS (`PostgisTestContainer`) exclusively in `:integration` alongside `IntegrationArchitectureTest`, and wire Cucumber-JVM 8.x on the JUnit 6 Platform inside `:integration` with an executable health feature verifying live Flyway/PostGIS migration, `200`/`503` public health responses matching the OpenAPI contract, and **Internal Management Port** isolation.

### Out of Scope

- Multi-stage Dockerfiles (`:app`, `web-static`), HAProxy routing configuration, `compose.yaml`, ephemeral runtime-generated mTLS certificate provisioning (`cert-init` and Spring Boot SSL Bundles), and updating `README.md` Docker Compose smoke verification (deferred to `compose-runtime-and-e2e`).
- Full 11-table multi-studio baseline database schema, RabbitMQ, SeaweedFS, and Mailpit (deferred to follow-up Milestone 1 changes).
- AsyncAPI 3.0 specifications, WebSockets/STOMP, `.well-known` endpoints, authentication flows, and domain scheduling features (deferred to Milestones 2 and 3).

## Capabilities

### New Capabilities

- `openapi-health-contract`: Authoritative OpenAPI 3.1 contract in `:api` for `GET /api/v1/health`, automated spec validation in `:api:check`, Spring Boot 4 / Jackson 3 Java interface and model generation under `org.larpconnect.merkhet.api.generated.*`, and TypeScript type generation under `frontend/src/generated/api.d.ts`.
- `postgis-migration-baseline`: Flyway migration bootstrap in `:persistence` starting with `V1__enable_postgis.sql`, strict startup validation, and JDBC adapters backing `DatabaseHealthCheck` (`SELECT 1`) and `PostGisReadinessCheck` behind `:domain` **Domain Port** interfaces.
- `backend-runtime-and-observability`: Executable Spring Boot 4.2 `:app` service with narrowed explicit module composition, **Virtual Threads**, secret-free 12-factor configuration, public `GET /api/v1/health` JSON endpoint, `X-Request-Id` correlation propagation, structured JSON Logback output with secret redaction, and an isolated **Internal Management Port** exposing Actuator **Liveness Probe** and **Readiness Probe** groups.
- `frontend-health-shell`: SolidJS + Vite + TypeScript web shell in `:frontend` querying same-origin `GET /api/v1/health` through generated OpenAPI TypeScript declarations, rendering **LarpSync** health status and server time with loading, error, and manual refresh states, `/api` dev proxying, and automated Vitest checks.
- `cucumber-testcontainers-harness`: Testcontainers-free **Ephemeral Credential** generation and ArchUnit Testcontainers-isolation enforcement (`noTestcontainersOutsideIntegration()`) in `:test`, paired with an `:integration`-exclusive Testcontainers 2.x PostgreSQL 18 + PostGIS fixture (`PostgisTestContainer`), `IntegrationArchitectureTest`, and Cucumber-JVM 8.x JUnit 6 test suite covering live database migration, health contract behavior, and management-port isolation.

### Modified Capabilities

- `gradle-build-foundation`: Extend `:frontend` Gradle verification bridging to run frozen-lockfile `pnpm` install and `generate:api` (tracking `api/src/main/resources/openapi/openapi.yaml` as an input) prior to real `lint`, `typecheck`, `test`, and `build` tasks.
- `repository-secret-hygiene`: Extend `.gitignore` frontend exclusions to cover generated OpenAPI TypeScript definitions (`frontend/src/generated/`).

## Impact

- **Build & version catalog:** Updates `gradle/libs.versions.toml`, `parent/build.gradle.kts`, `build-logic/build.gradle.kts`, and `build-logic/src/main/kotlin/merkhet.spring-app.gradle.kts` to register Spring Boot Gradle plugin, modular Spring Boot 4.2 starters (`webmvc`, `jdbc`, `flyway`, `actuator`, `validation`, `test`), PostgreSQL driver + Flyway PostgreSQL adapter, `logstash-logback-encoder` (9.0+, Jackson 3 compatible), `org.openapi.generator` Gradle plugin, Testcontainers 2.x PostgreSQL module, Cucumber-JVM 8.x (`cucumber-java`, `cucumber-spring`, `cucumber-junit-platform-engine`), and `junit-platform-suite`.
- **Modules modified:** `:api`, `:domain`, `:persistence`, `:app`, `:test`, `:integration`, `:frontend`, and root `.gitignore` (plus updating `MerkhetArchitectureTest` to supply collaborator stubs for the non-Boot `AnnotationConfigApplicationContext` wiring test).
- **CI & developer runtime:** Running `./gradlew :integration:check` (and therefore `./gradlew check build`) now requires a reachable Docker daemon for Testcontainers PostgreSQL 18 + PostGIS (verified available locally on WSL and preinstalled on GitHub Actions `ubuntu-latest`). Initial dependency pulls require network access for Maven Central, Gradle Plugin Portal, npm registry, and Docker Hub (`postgis/postgis`).
- **Downstream change unlocked:** `compose-runtime-and-e2e` packages the `:app` executable JAR and `:frontend` `dist/` bundle behind HAProxy, upgrades PostgreSQL auth from **Ephemeral Credential** passwords to ephemeral runtime-generated mTLS via Spring Boot SSL Bundles, and adds Compose end-to-end verification.
