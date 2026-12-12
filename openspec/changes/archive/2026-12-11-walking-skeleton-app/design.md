## Context

With `bootstrap-build-and-modules` archived and synced to `openspec/specs/`, **Merkhet** (`org.larpconnect.merkhet`, published externally as **LarpSync**) has a passing Gradle `9.9.4` Kotlin DSL build targeting Java 25 LTS with Spring Boot BOM `4.2.0`, Spring Framework `7.1.0`, JUnit BOM `6.1.3`, and `archunit-junit6` `1.5.1`. However, the modules currently contain only empty placeholder `@Configuration` classes, a non-executable `:app` stub, a placeholder `IntegrationBootstrapTest`, and echo-only scripts in `frontend/package.json`.

### Prior ADR Audit (`adr/`)

All files currently present under `../../../adr/` were checked (none declare a `Supersedes` field):

- **In force (`Accepted`):**
  - `ADR-0001` (`../../../adr/0001-explicit-spring-module-configuration.md`): Spring Boot 4 with one explicit public **Module Configuration** class per library module, imported strictly by `:app` (the **Module Composition Root**); no broad scanning.
  - `ADR-0002` (`../../../adr/0002-multi-module-gradle-dag-layout.md`): Twelve-module acyclic Gradle layout with **Package-to-Module Parity** (`org.larpconnect.merkhet.<module>`).
  - `ADR-0003` (`../../../adr/0003-centralize-versions-in-catalog-and-platforms.md`): Single **Version Catalog** (`gradle/libs.versions.toml`) feeding `build-logic` and `:parent`, with `:bom` constraining local Java modules.
- **Under review (`Proposed`, already active in `build-logic` and `:test`):**
  - `ADR-0004` (`../../../adr/0004-jspecify-and-nullaway-default-nullability.md`): JSpecify `@NullMarked` package contracts enforced by Error Prone + NullAway in JSpecify mode.
  - `ADR-0005` (`../../../adr/0005-archunit-junit6-and-isolation-enforcement.md`): `archunit-junit6` structural enforcement and conservative **Pure Factory Isolation** alongside review-backed **IOSP-Lite**.

This design complies fully with all three in-force ADRs and both proposed ADRs; no prior ADR requires supersession.

### Relevant Existing Codebase Hooks

- `build-logic/src/main/kotlin/merkhet.java-conventions.gradle.kts`, `config/spotbugs/exclude.xml`, and `test/src/main/java/org/larpconnect/merkhet/test/ArchitectureRules.java` already exclude `/build/generated/` paths and `*.generated.*` packages from Spotless, Checkstyle, Error Prone/NullAway, SpotBugs, JaCoCo, `@NullMarked` checks, and **Pure Factory Isolation**.
- `ArchitectureRules.noBroadComponentScanning()` requires `@SpringBootApplication` to specify `scanBasePackageClasses` narrowed to `org.larpconnect.merkhet.app` and forbids `scanBasePackages`.
- `app/src/test/java/org/larpconnect/merkhet/app/MerkhetArchitectureTest.java` instantiates `AnnotationConfigApplicationContext(MerkhetApplicationConfiguration.class)` without Spring Boot auto-configuration, so adding `JdbcClient`-dependent `@Bean` methods to `PersistenceConfiguration` requires registering collaborator mocks in that test before refreshing the context.
- Docker daemon (`29.1.3`) is running in the local WSL environment, matching GitHub Actions `ubuntu-latest` where Docker is preinstalled for Testcontainers.
- `.github/workflows/ci.yml` caches pnpm with `run_install` unset and invokes `./gradlew check build` directly, so `:frontend` must invoke `pnpm install --frozen-lockfile` inside Gradle so CI installs workspace dependencies automatically.

See `proposal.md` for motivation and scope, and `specs/*/spec.md` for normative delta specifications.

## Goals / Non-Goals

**Goals:**

- Establish a **Contract-First API** pipeline from a single OpenAPI 3.1 spec (`api/src/main/resources/openapi/openapi.yaml`) into Spring Boot 4 / Jackson 3 Java server interfaces (`:api`) and TypeScript contract definitions (`:frontend`).
- Back `GET /api/v1/health` with a real PostgreSQL `SELECT 1` query and initialize PostGIS via Flyway `V1__enable_postgis.sql` while keeping `:domain` decoupled from JDBC.
- Produce a runnable Spring Boot 4.2 executable JAR in `:app` with **Virtual Threads**, secret-free 12-factor configuration, structured JSON logging with `X-Request-Id` correlation and secret scrubbing, and an isolated **Internal Management Port** exposing **Liveness Probe** and **Readiness Probe** checks.
- Deliver a minimal SolidJS + Vite + TypeScript frontend in `:frontend` displaying live **LarpSync** health data from same-origin `/api/v1/health`, backed by Vitest tests and Vite dev proxying.
- Establish the Layer 2 Cucumber-JVM 8.x on JUnit 6 integration suite and `IntegrationArchitectureTest` exclusively in `:integration`, using an `:integration`-scoped Testcontainers 2.x PostgreSQL 18 + PostGIS helper (`PostgisTestContainer`) authenticated with a runtime-generated **Ephemeral Credential** from `:test` (`EphemeralCredentials`), while enforcing zero Testcontainers usage outside `:integration` via `:test` `ArchitectureRules.noTestcontainersOutsideIntegration()`.
- Keep `wsl ./gradlew check build` green with Gradle daemon and configuration-cache reuse intact and all unit modules meeting JaCoCo 85% line / 90% branch gates.

**Non-Goals:**

- Dockerfiles for `:app` and `web-static`, HAProxy routing, `compose.yaml`, and ephemeral runtime-generated mTLS (`cert-init` + Spring Boot SSL Bundles) — all deferred to `compose-runtime-and-e2e`.
- The 11-table multi-studio baseline schema, RabbitMQ, SeaweedFS, and Mailpit — deferred to subsequent Milestone 1 changes.
- AsyncAPI 3.0 contracts, STOMP/WebSockets, JTE admin views, authentication, and domain scheduling endpoints — deferred to Milestones 2 and 3.

## Architecture Overview (Strict C4)

Diagrams follow plain Mermaid syntax (`flowchart` and `sequenceDiagram`) with strict C4 element labeling and level boundaries. Level 1 (System Context) is omitted because external system context is unchanged from `bootstrap-build-and-modules` aside from runtime container image resolution, and Deployment is omitted until Docker Compose lands in `compose-runtime-and-e2e`.

### Level 2: Container Diagram (Local Walking Skeleton Runtime)

```mermaid
flowchart TB
  user["User or Developer Browser [Person]: Loads the web shell to inspect backend status"]
  operator["Operator or Health Checker [Person]: Queries internal operational probes"]

  subgraph system["LarpSync / Merkhet System [Software System]"]
    frontend["Frontend Web Shell [Container: SolidJS, Vite, TypeScript]"]
    backend["Merkhet Server Application [Container: Spring Boot 4.2, Java 25 executable JAR]"]
    db["Primary Database [Container: PostgreSQL 18 with PostGIS 3.6]"]
  end

  user -->|"Loads UI and triggers GET /api/v1/health (HTTP, same-origin or Vite proxy)"| frontend
  frontend -->|"Requests GET /api/v1/health (HTTP/JSON)"| backend
  operator -->|"Queries /actuator/health/liveness and /readiness on Internal Management Port (HTTP/JSON)"| backend
  backend -->|"Runs Flyway V1, SELECT 1, and pg_extension probe (JDBC/TCP)"| db
```

- **Boundary:** Three runtime containers participate in this change; in local development, Vite serves the frontend and proxies `/api` to the backend, while in `:integration`, Cucumber drives the booted server container and PostgreSQL container directly.
- **Port isolation:** Public API traffic targets `server.port` (default `8080`), while Spring Actuator probes listen exclusively on the separate **Internal Management Port** (`management.server.port`, default `8081`).
- **Database auth (interim):** `:integration` connects to PostgreSQL 18 + PostGIS using a runtime-generated **Ephemeral Credential** password over loopback; `compose-runtime-and-e2e` upgrades container-to-container auth to ephemeral mTLS via Spring Boot SSL Bundles.
- **Build-only exclusions:** Code generators (`openapi-generator`, `openapi-typescript`) are compile-time tools rather than runtime containers.
- **Assumptions:** Same-origin `/api/v1/health` routing requires no wildcard CORS header configuration on `:app`.

### Level 3: Component Diagram (Merkhet Server Application)

```mermaid
flowchart TB
  client["Frontend Web Shell [Container: SolidJS + Vite]"]
  probe["Operator or Health Checker [Person]"]
  db["Primary Database [Container: PostgreSQL 18 + PostGIS 3.6]"]

  subgraph backend["Merkhet Server Application [Container: Spring Boot 4.2 executable JAR]"]
    filter["CorrelationIdFilter [Component: :app servlet filter]"]
    controller["HealthController [Component: :app REST controller]"]
    factory["HealthResponseFactory [Component: :app pure factory]"]
    indicator["PostGisHealthIndicator [Component: :app Actuator HealthIndicator]"]
    contract["HealthApi and HealthResponse [Component: :api generated OpenAPI contract]"]
    ports["DatabaseHealthCheck and PostGisReadinessCheck [Component: :domain pure Java ports]"]
    adapters["JdbcDatabaseHealthCheck and JdbcPostGisReadinessCheck [Component: :persistence JDBC adapters]"]
    flyway["Flyway V1 Migration [Component: :persistence SQL migration V1__enable_postgis.sql]"]
  end

  client -->|"GET /api/v1/health (HTTP, public port)"| filter
  filter -->|"Dispatches request with MDC requestId"| controller
  controller -.->|"Implements interface and uses model"| contract
  controller -->|"Invokes isHealthy()"| ports
  controller -->|"Delegates DTO instantiation"| factory
  factory -->|"Constructs immutable response"| contract
  probe -->|"GET /actuator/health/readiness (HTTP, management port)"| indicator
  indicator -->|"Invokes isPostGisInstalled()"| ports
  adapters -.->|"Implements ports"| ports
  adapters -->|"Executes SELECT 1 and pg_extension check (Spring JdbcClient)"| db
  flyway -->|"Executes CREATE EXTENSION IF NOT EXISTS postgis on startup"| db
```

- **Boundary:** Every runtime component lives inside its owning Java module package (`org.larpconnect.merkhet.<module>..`) and is wired solely by its module's single public **Module Configuration** class imported into `:app`.
- **Inversion of control:** `:app` depends on `:domain`'s **Domain Port** interfaces rather than `:persistence`'s JDBC classes; `PersistenceConfiguration` exports the adapter beans when `JdbcClient` is supplied by Spring Boot auto-configuration.
- **Factory isolation:** `HealthResponseFactory` isolates `new` construction of the generated `HealthResponse` DTO so `HealthController` never mixes object creation with collaborator calls (**Pure Factory Isolation**).
- **Empty sibling modules:** `:common` and `:messaging` stay imported in `MerkhetApplicationConfiguration` with no new runtime components added in this change.
- **Assumptions:** Spring Boot's built-in `db` Actuator indicator runs alongside the custom `postgis` indicator inside the `readiness` probe group.

### Dynamic Diagram: Public `GET /api/v1/health` Flow

```mermaid
sequenceDiagram
  actor User as User Browser
  participant UI as Frontend Web Shell (SolidJS)
  participant Filter as CorrelationIdFilter (:app)
  participant Ctrl as HealthController (:app)
  participant Port as JdbcDatabaseHealthCheck (:persistence)
  participant DB as PostgreSQL 18 + PostGIS

  User->>UI: Open page or click Refresh
  UI->>Filter: GET /api/v1/health (Accept: application/json)
  Filter->>Filter: Sanitize X-Request-Id or generate UUID; bind MDC requestId
  Filter->>Ctrl: Forward request
  Ctrl->>Port: isHealthy()
  Port->>DB: SELECT 1
  alt Query returns 1
    DB-->>Port: 1
    Port-->>Ctrl: true
    Ctrl-->>Filter: 200 OK {service: "LarpSync", status: "ok", serverTime}
  else DataAccessException or unexpected result
    DB-->>Port: Error / timeout
    Port-->>Ctrl: false (logs redacted warning)
    Ctrl-->>Filter: 503 Service Unavailable {service: "LarpSync", status: "degraded", serverTime}
  end
  Filter->>Filter: Clear MDC in finally; attach X-Request-Id response header
  Filter-->>UI: HTTP response with JSON payload
  UI-->>User: Render status and formatted UTC timestamp
```

- **Boundary:** Database exceptions terminate inside `JdbcDatabaseHealthCheck` and never propagate raw JDBC messages or stack traces into the public JSON payload.
- **Error path:** Network failures (where no `200` or `503` JSON body arrives) are surfaced by the SolidJS `healthClient` wrapper as an unreachable state with retry enabled.

## OpenAPI 3.1 Contract Specification (`api/src/main/resources/openapi/openapi.yaml`)

```yaml
openapi: 3.1.0
info:
  title: LarpSync API
  version: 0.1.0
  description: Contract-first HTTP API for LarpSync (Merkhet).
paths:
  /api/v1/health:
    get:
      tags:
        - Health
      operationId: getSystemHealth
      summary: Report public service health and current UTC server time
      responses:
        '200':
          description: Service and database connectivity check succeeded
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/HealthResponse'
        '503':
          description: Service is reachable but the database connectivity check failed
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/HealthResponse'
components:
  schemas:
    HealthResponse:
      type: object
      additionalProperties: false
      required:
        - service
        - status
        - serverTime
      properties:
        service:
          type: string
          enum:
            - LarpSync
          description: Published product identifier.
        status:
          type: string
          enum:
            - ok
            - degraded
          description: High-level service availability state.
        serverTime:
          type: string
          format: date-time
          description: Current server clock timestamp in UTC (ISO-8601).
```

*(Using single-value `enum: [LarpSync]` instead of JSON Schema 2020-12 `const` maintains strict contract semantics while avoiding template quirks in Java OpenAPI generators.)*

## Decisions

1. **Authoritative OpenAPI 3.1 location and minimal public payload:**
   - *Choice:* Place the contract at `api/src/main/resources/openapi/openapi.yaml` defining `GET /api/v1/health` with `service` (`"LarpSync"`), `status` (`"ok" | "degraded"`), and UTC ISO-8601 `serverTime` (`additionalProperties: false`), packaging it on the classpath for traceability without exposing internal DB versions or Actuator status details publicly.
   - *Rationale:* Satisfies `glossary/business.md` (public name `LarpSync`), matches `DESIGN.md`'s separation of public routes from internal Actuator diagnostics, and introduces the `serverTime` convention reused by Milestone 2 sync.
   - *Alternatives considered:* Exposing `/actuator/health` directly to the browser (leaks infrastructure metadata and has no OpenAPI-generated client contract); putting `openapi.yaml` at the repository root (splits ownership away from `:api`).

2. **Java server codegen in `:api` via `org.openapi.generator` (`7.28+`):**
   - *Choice:* Add `org.openapi.generator` (latest stable `7.x`, `>= 7.28.0`) to `gradle/libs.versions.toml`, configure `openApiValidate` (wired into `:api:check`) and `openApiGenerate` (wired as input dependency of `compileJava`) with `generatorName = "spring"`, `outputDir = layout.buildDirectory.dir("generated/sources/openapi")`, packages `org.larpconnect.merkhet.api.generated.{api,model,invoker}`, and config options: `useSpringBoot4 = "true"`, `useJackson3 = "true"`, `useJakartaEe = "true"`, `interfaceOnly = "true"`, `skipDefaultInterface = "true"`, `useTags = "true"`, `dateLibrary = "java8"`, `annotationLibrary = "none"`, `documentationProvider = "none"`, `openApiNullable = "false"`, and `useBeanValidation = "true"`. Enable `useRecords = "true"` if the resolved `7.x` template emits valid Java 25 Jackson 3 records without compilation errors; otherwise fall back to generated standard POJO DTOs and document the exact option used in `tasks.md` execution output.
   - *Rationale:* Fits directly into pre-existing `build/generated/**` and `*.generated.*` exclusions in `merkhet.java-conventions` and `ArchitectureRules`, avoids dragging legacy Swagger annotation artifacts or Jackson 2 `jackson-databind-nullable` onto a Spring Boot 4.2 / Jackson 3 classpath, and prevents `ApiUtil` helper clutter or package cycles.
   - *Alternatives considered:* Writing controller interfaces and DTOs by hand (violates spec-first contract generation requirement); `openapi-processor-spring` (smaller community and fewer Spring Boot 4 / Jackson 3 releases than `openapi-generator`).

3. **TypeScript OpenAPI contract generation via `openapi-typescript` + `openapi-fetch`:**
   - *Choice:* Use `openapi-typescript` as a devDependency to generate `frontend/src/generated/api.d.ts` directly from `../api/src/main/resources/openapi/openapi.yaml`, paired with `openapi-fetch` (`createClient<paths>({ baseUrl: "" })`) at runtime. Add `frontend/src/generated/` to `.gitignore`.
   - *Rationale:* Native OpenAPI 3.1 / JSON Schema Draft 2020-12 support, near-zero runtime overhead (~6 KB), clean `{ data, error, response }` ergonomics inside SolidJS `createResource` (handling both `200` `data` and `503` `error` typed payloads cleanly!), and zero merge noise from generated class forests.
   - *Alternatives considered:* `openapi-generator`'s `typescript-fetch` (heavy class-based SDK, weaker OpenAPI 3.1 union/schema fidelity); manually maintained TypeScript interfaces (allows silent drift from `openapi.yaml`).

4. **Pure Java Domain Ports in `:domain` and JDBC adapters in `:persistence`:**
   - *Choice:* Define `@NullMarked` package `org.larpconnect.merkhet.domain.health` with `@FunctionalInterface` interfaces `DatabaseHealthCheck` (`boolean isHealthy()`) and `PostGisReadinessCheck` (`boolean isPostGisInstalled()`). Implement `JdbcDatabaseHealthCheck` (`SELECT 1`) and `JdbcPostGisReadinessCheck` (`SELECT extversion FROM pg_extension WHERE extname = 'postgis'`) under `org.larpconnect.merkhet.persistence.health` using Spring's `JdbcClient`, catching `DataAccessException` to log a brief credential-free warning and return `false`. Export both via pure-factory `@Bean` methods inside `PersistenceConfiguration`.
   - *Rationale:* Keeps `:domain` framework- and JDBC-free, honors `ADR-0001` (single public **Module Configuration**, zero cross-module `@Import`), satisfies **Pure Factory Isolation**, and makes Layer 1 unit testing trivial across `:domain`, `:persistence`, and `:app` to exceed 85% line / 90% branch JaCoCo gates.
   - *Alternatives considered:* Injecting `DataSource` or `JdbcClient` directly inside `:app`'s `HealthController` (bypasses `:persistence` and mixes SQL concerns into the HTTP adapter); using Hibernate/JPA for `SELECT 1` (unnecessary ORM startup complexity before domain entities exist in Milestone 2).

5. **Flyway migration baseline (`V1__enable_postgis.sql`):**
   - *Choice:* Place `V1__enable_postgis.sql` containing `CREATE EXTENSION IF NOT EXISTS postgis;` at `persistence/src/main/resources/db/migration/V1__enable_postgis.sql`, driven by `spring-boot-starter-flyway`, `org.flywaydb:flyway-database-postgresql`, and runtime `org.postgresql:postgresql` with `spring.flyway.enabled=true` and `spring.flyway.validate-on-migrate=true` (leaving `baseline-on-migrate` disabled so migrations apply deterministically from an empty schema).
   - *Rationale:* Confirms real Flyway + PostGIS operation without prematurely freezing the 11 domain tables reserved for the follow-up `baseline-database-schema` Milestone 1 change.
   - *Alternatives considered:* Enabling PostGIS via a container init shell script instead of Flyway (leaves Flyway untested until Milestone 2).

6. **Spring Boot 4.2 `:app` packaging, modular starters, and `MerkhetApplication` composition:**
   - *Choice:* Add `spring-boot-gradle-plugin` (version `4.2.0` from `gradle/libs.versions.toml`) to `build-logic` and apply `id("org.springframework.boot")` in `merkhet.spring-app.gradle.kts` (disabling Spring Boot's default `jar` classifier conflicts cleanly if `:bom` references `:app`, keeping `bootJar` enabled). Use Spring Boot 4.2 modular starters (`spring-boot-starter-webmvc`, `spring-boot-starter-jdbc`, `spring-boot-starter-flyway`, `spring-boot-starter-actuator`, `spring-boot-starter-validation`, `spring-boot-starter-test`). Create `org.larpconnect.merkhet.app.MerkhetApplication` annotated with `@SpringBootApplication(scanBasePackageClasses = MerkhetApplication.class)` and `@Import(MerkhetApplicationConfiguration.class)`, wiring `Clock.systemUTC()`, `HealthResponseFactory`, `HealthController`, `PostGisHealthIndicator`, and `CorrelationIdFilter` explicitly via `@Bean` methods in `MerkhetApplicationConfiguration` (or `@Configuration` bean registration scoped to `:app`). Configure `application.yaml` with `spring.application.name: merkhet`, `spring.threads.virtual.enabled: true`, and `MERKHET_DB_URL` / `MERKHET_DB_USERNAME` / `MERKHET_DB_PASSWORD` defaulting to empty strings. Update `MerkhetArchitectureTest` to register a Mockito mock `JdbcClient` on its standalone `AnnotationConfigApplicationContext` before `refresh()`.
   - *Rationale:* Strictly complies with `ADR-0001` and `ArchitectureRules.noBroadComponentScanning()`, leaves zero static credentials in configuration, and avoids pulling unnecessary starters.
   - *Alternatives considered:* Keeping a plain JAR without the Spring Boot plugin (cannot produce a runnable executable service for local runs or the upcoming Dockerfile).

7. **Internal Management Port for Actuator probes:**
   - *Choice:* Set `server.port: ${MERKHET_HTTP_PORT:8080}`, `management.server.port: ${MERKHET_MANAGEMENT_PORT:8081}`, `management.endpoints.web.exposure.include: health`, `management.endpoint.health.probes.enabled: true`, `management.endpoint.health.group.readiness.include: readinessState,db,postgis`, and `management.endpoint.health.show-details: always` (strictly scoped to the separate internal management port; integration tests bind `management.server.port=0`). Register `PostGisHealthIndicator` (named `postgis`) returning `Health.up()` when `PostGisReadinessCheck.isPostGisInstalled()` is `true` and `Health.down()` otherwise.
   - *Rationale:* Prevents public exposure of `/actuator/health` while giving HAProxy and operators accurate internal liveness/readiness separation (liveness stays `UP` even if PostgreSQL restarts transiently).
   - *Alternatives considered:* Serving `/actuator/health` on port `8080` and relying exclusively on reverse-proxy URL filtering (weaker defense-in-depth).

8. **Structured JSON logging with Logback and secret redaction:**
   - *Choice:* Add `net.logstash.logback:logstash-logback-encoder` (latest stable `9.0+`, native Jackson 3 `tools.jackson.*` compatibility) in `gradle/libs.versions.toml` and `:parent`, configured in `app/src/main/resources/logback-spring.xml` to emit single-line JSON to `stdout` including `requestId` and `tenantId` MDC fields, service field `merkhet`, and a masking rule redacting `Bearer <token>`, `Authorization`, `Cookie`/`Set-Cookie`, `password`, `secret`, and `token` values with `[REDACTED]`. Implement `org.larpconnect.merkhet.app.logging.CorrelationIdFilter` (extending `OncePerRequestFilter`) that accepts an incoming `X-Request-Id` matching `^[A-Za-z0-9._-]{1,64}$` (otherwise generating a random UUID), stores it in MDC under `requestId`, copies it to the response header `X-Request-Id`, and clears MDC `requestId` in `finally`.
   - *Rationale:* Directly satisfies `DESIGN.md` Milestone 1 JSON logging, MDC correlation, and automatic secret scrubbing while staying compatible with Spring Boot 4.2's Jackson 3 runtime; sanitizing incoming `X-Request-Id` prevents header-injection and unbounded-log abuse.
   - *Alternatives considered:* Spring Boot's built-in `logging.structured.format.console=logstash` (simpler zero-dependency setup, but lacks declarative regex value masking built into `logstash-logback-encoder` without writing more custom formatter plumbing).

9. **SolidJS + Vite + TypeScript frontend shell and Gradle integration:**
   - *Choice:* Configure `frontend/package.json` (preserving `"packageManager": "pnpm@12.9.1"`) with `solid-js`, `openapi-fetch`, and devDependencies `vite`, `vite-plugin-solid`, `typescript`, `openapi-typescript`, `vitest`, `@solidjs/testing-library`, `@testing-library/jest-dom`, `jsdom`, `eslint`, `@eslint/js`, `typescript-eslint`, `eslint-plugin-solid`, and `globals`. Implement:
     - `frontend/src/api/healthClient.ts`: wraps `createClient<paths>({ baseUrl: "" })`, fetches `GET /api/v1/health`, handles `200` (`data`), `503` (typed `error` payload when matching `{ service, status, serverTime }`), and network/unexpected failures via a discriminated union result type.
     - `frontend/src/App.tsx`: displays **LarpSync** service heading, health status badge (`ok` / `degraded` / `unreachable`), UTC server time, loading state, and a `Refresh` button calling SolidJS `createResource`'s `refetch`.
     - `frontend/vite.config.ts`: enables `vite-plugin-solid`, proxies `/api` to `process.env.MERKHET_API_ORIGIN ?? "http://localhost:8080"`, and keeps Vitest test configuration cleanly wired (`environment: "jsdom"`).
     - `frontend/build.gradle.kts`: adds configuration-cache-safe typed `Exec` tasks `pnpmInstall` (`pnpm install --frozen-lockfile`, inputs `package.json` + `pnpm-lock.yaml`, output `node_modules/.modules.yaml`) and `pnpmGenerateApi` (`pnpm run generate:api`, `dependsOn(pnpmInstall)`, input `../api/src/main/resources/openapi/openapi.yaml`, output `src/generated/api.d.ts`), wiring `pnpmLint`, `pnpmTypecheck`, `pnpmTest`, and `pnpmBuild` to depend on `pnpmGenerateApi` with explicit input files/dirs and build output (`dist/`).
   - *Rationale:* Matches `DESIGN.md`'s SolidJS + Vite stack, compiles a static bundle ready for `web-static` in `compose-runtime-and-e2e`, and ensures `wsl ./gradlew check build` works cleanly from a fresh checkout in GitHub Actions without editing `.github/workflows/ci.yml`.
   - *Note on `pnpm-lock.yaml`:* Installing real frontend packages updates `frontend/pnpm-lock.yaml`, which is committed so CI `--frozen-lockfile` builds remain reproducible.

10. **Testcontainers-free `:test` (`EphemeralCredentials` + ArchUnit) and exclusive Testcontainers 2.x + Cucumber-JVM 8.x suite (`:integration`):**
    - *Choice:* Pin Testcontainers `2.x` (`org.testcontainers:testcontainers-bom` / `org.testcontainers:testcontainers-postgresql`, latest stable `2.x` `>= 2.0.5`) and Cucumber-JVM `8.x` (`io.cucumber:cucumber-bom`, `cucumber-java`, `cucumber-spring`, `cucumber-junit-platform-engine`, latest stable `8.x` `>= 8.1.0`) plus `org.junit.platform:junit-platform-suite` (versionless via `junit-bom` `6.1.3`) in `gradle/libs.versions.toml` and `:parent`.
    - Keep `:test` strictly Testcontainers-free: create `org.larpconnect.merkhet.test.EphemeralCredentials` (generating 32-byte `SecureRandom` base64url strings) and add `ArchitectureRules.noTestcontainersOutsideIntegration()` to `ArchitectureRules` (forbidding `org.testcontainers..` dependencies outside `org.larpconnect.merkhet.integration..`).
    - Keep Testcontainers and Cucumber exclusively in `:integration` (which contains ONLY Cucumber integration tests and ArchUnit restriction tests per `AGENTS.md` §5): create `org.larpconnect.merkhet.integration.steps.PostgisTestContainer` wrapping the Testcontainers 2.x `PostgreSQLContainer` configured with `DockerImageName.parse("postgis/postgis:18-3.6-alpine").asCompatibleSubstituteFor("postgres")`, database `merkhet`, username `merkhet`, and `EphemeralCredentials.generatePassword()` (avoiding deprecated JUnit 4/5 class-level annotations; starting explicitly once per JVM suite with container lifecycle managed cleanly via Testcontainers Ryuk / shutdown hook so Cucumber Spring contexts share a single fast container instance).
    - Also in `:integration`, create JUnit 6 `@Suite` runner `org.larpconnect.merkhet.integration.CucumberIntegrationTest` (`@IncludeEngines("cucumber")`, `@SelectClasspathResource("features")`, glue `org.larpconnect.merkhet.integration.steps`), `org.larpconnect.merkhet.integration.IntegrationArchitectureTest` (running `ArchitectureRules`), and `CucumberSpringConfiguration` (`@CucumberContextConfiguration`, `@SpringBootTest(classes = {MerkhetApplication.class, ToggleableHealthTestConfiguration.class}, webEnvironment = WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")`), where `ToggleableHealthTestConfiguration` wraps the real `JdbcDatabaseHealthCheck` in a `@Primary` pass-through `AtomicBoolean` toggle reset to healthy (`true`) in a Cucumber `@After` hook so the degraded `503` scenario exercises the full HTTP stack without disrupting sibling scenarios or killing the container. Author `integration/src/test/resources/features/system_health.feature` using domain-level Gherkin wording verifying Flyway/PostGIS enablement, `200 ok` payload shape (and `X-Request-Id` header), `503 degraded` payload without internal details, and isolated `UP` readiness/liveness on the **Internal Management Port** (`404` on the public port).
    - *Rationale:* Honors `AGENTS.md` §5 (`:integration` contains only Cucumber integration tests and ArchUnit restriction tests, and Testcontainers is never used outside `:integration`), matches Cucumber 8's native JUnit Platform 6 support, keeps zero static passwords even in tests, and avoids flaky multi-container restarts.
    - *Alternatives considered:* Stopping the Docker container mid-suite to test HTTP `503` (slow and race-prone when sharing a HikariCP connection pool); placing Testcontainers helpers in `:test` or running Testcontainers tests inside `:persistence`/`:app` (violates `AGENTS.md` §5's `:integration`-only Testcontainers rule).

11. **Planned durable ADRs (authored in the `adr` step, one decision per file):**
    - `../../../adr/0006-java-openapi-server-codegen.md` (`Proposed`)
    - `../../../adr/0007-typescript-openapi-client-codegen.md` (`Proposed`)
    - `../../../adr/0008-cucumber-junit6-and-testcontainers-harness.md` (`Proposed`)

## Risks / Trade-offs

- **[`org.openapi.generator` Gradle configuration-cache compatibility on Gradle 9.9.4] ->** Older plugin releases occasionally capture `Project` references during `openApiGenerate` or `openApiValidate`. *Mitigation:* Pin the latest `7.x` release (`>= 7.28.0`), bind `inputSpec` and `outputDir` through lazy provider strings without task-execution `project` lookups, and confirm a second `wsl ./gradlew check` reuses the configuration cache entry; if a specific upstream task triggers a known cache problem, apply `notCompatibleWithConfigurationCache` strictly to that task only as a last resort and record the upstream issue reference.
- **[`useRecords = "true"` interaction with `useSpringBoot4` / `useJackson3` or `NullAway`] ->** Generated `record` models occasionally interact differently with Bean Validation or generated builder imports depending on the exact `7.28.x` patch. *Mitigation:* Verify `:api:compileJava :api:check` immediately in the `:api` slice; keep generated code in `org.larpconnect.merkhet.api.generated.*` (excluded from NullAway), and disable `useRecords` only if the Spring Boot 4 / Jackson 3 template produces invalid code.
- **[Testcontainers 2.x package relocation & Docker image pull time] ->** Testcontainers 2.x relocated `PostgreSQLContainer` (e.g., to `org.testcontainers.postgresql.PostgreSQLContainer`) and pulling `postgis/postgis:18-3.6-alpine` on cold runners adds initial download latency (and ARM64 vs. AMD64 availability varies by `-alpine` suffix). *Mitigation:* Verify the exact 2.x class import during `:integration` compilation and confirm `postgis/postgis:18-3.6-alpine` pulls cleanly on WSL `x86_64` (falling back to `postgis/postgis:18-3.6` Debian variant if the Alpine tag is unavailable on Docker Hub).
- **[Spring Boot 4.2 Actuator `HealthIndicator` package reorganization] ->** Spring Boot 4.0+ modularized several Actuator packages (e.g., `org.springframework.boot.health.contributor.Health` / `HealthIndicator` vs. `org.springframework.boot.actuate.health.*`). *Mitigation:* Resolve the exact Spring Boot 4.2.0 `HealthIndicator` import against the compiled classpath during `:app` implementation rather than assuming Spring Boot 3 package names.
- **[`openapi-generator` `interfaceOnly` return type with NullAway at `:app` boundary] ->** Unannotated generated methods in `org.larpconnect.merkhet.api.generated` are treated as unannotated/optimistic code when implemented inside `@NullMarked` `org.larpconnect.merkhet.app.health`. *Mitigation:* Keep `HealthController.getSystemHealth()` returning a non-null `ResponseEntity<HealthResponse>` built strictly by `HealthResponseFactory` and verify with `wsl ./gradlew :app:compileJava`.
- **[JaCoCo 85% line / 90% branch coverage on `MerkhetApplication.main` and `CorrelationIdFilter`] ->** Uncalled `main(String[] args)` methods and exception branches lower bundle coverage ratio in small modules. *Mitigation:* Write focused Layer 1 unit tests for `HealthController`, `HealthResponseFactory`, `PostGisHealthIndicator`, `CorrelationIdFilter` (valid header, invalid/overlong header, missing header, MDC cleared on exception), `Logback` JSON redaction configuration (capturing appender output with a `ListAppender` or `ByteArrayOutputStream` and parsing with Jackson 3), `JdbcDatabaseHealthCheck` (returns `1`, returns empty/non-`1`, throws `DataAccessException`), and `JdbcPostGisReadinessCheck` (row present, row absent, throws `DataAccessException`).
- **[`Pure Factory Isolation` on `PersistenceConfiguration`, `CorrelationIdFilter`, and `PostgisTestContainer`] ->** Any method mixing `new` on a non-`java.lang`/`java.util`/`Throwable` type with collaborator calls fails `ArchitectureRules.pureFactoryIsolation()`. *Mitigation:* Isolate object construction inside pure factory methods (`HealthResponseFactory`, pure `@Bean` factory methods, static creation methods in `PostgisTestContainer`) matching `glossary/technical.md`'s definition of **Pure Factory Isolation**.
- **[`MerkhetArchitectureTest` standalone context failure] ->** `MerkhetArchitectureTest` currently constructs `AnnotationConfigApplicationContext(MerkhetApplicationConfiguration.class)` without auto-configured `JdbcClient`. *Mitigation:* Register a mock `JdbcClient` bean via `context.registerBean(JdbcClient.class, () -> mock(JdbcClient.class))` before `context.refresh()`.
- **[`:frontend` `pnpmInstall` running in WSL/CI sandbox environments] ->** On Windows hosts, Gradle commands run inside WSL where network access is needed the first time npm packages populate the pnpm store; CI already caches the store via `pnpm/action-setup@v6` referencing `frontend/pnpm-lock.yaml`. *Mitigation:* Wire accurate inputs (`package.json`, `pnpm-lock.yaml`) and output (`node_modules/.modules.yaml`) so warm runs mark `pnpmInstall` `UP-TO-DATE` with zero network calls.
- **[`spring-boot` plugin modifying `:app` JAR artifacts consumed by `:integration`] ->** In Spring Boot's Gradle plugin, `jar` generates `*-plain.jar` while `bootJar` generates the executable fat JAR; ensure `:integration`'s `testImplementation(project(":app"))` resolves classes cleanly against `:app`'s plain jar (Spring Boot's default `jar` task stays enabled in Boot 4). *Mitigation:* Verify `:app:bootJar` produces an executable archive and `:integration:compileTestJava` resolves `MerkhetApplication` without overriding `jar.enabled = false`.

## Migration Plan

1. Sequential foundation updates first: `.gitignore` (`frontend/src/generated/`), `gradle/libs.versions.toml`, `parent/build.gradle.kts`, `build-logic/build.gradle.kts`, `build-logic/src/main/kotlin/merkhet.spring-app.gradle.kts`, and the authoritative `api/src/main/resources/openapi/openapi.yaml` contract + `:api` OpenAPI codegen configuration.
2. Parallel vertical module slices once Step 1 compiles: `:domain` health ports, `:frontend` SolidJS + Vite + `openapi-typescript` shell, and `:test` `EphemeralCredentials` + `ArchitectureRules.noTestcontainersOutsideIntegration()`.
3. Dependent adapter and app slices: `:persistence` (`V1__enable_postgis.sql` + JDBC adapters + unit tests), then `:app` (`MerkhetApplication`, `HealthController`, `HealthResponseFactory`, `PostGisHealthIndicator`, `CorrelationIdFilter`, `logback-spring.xml`, `application.yaml`, unit tests, updated `MerkhetArchitectureTest`).
4. Layer 2 acceptance slice: `:integration` (`PostgisTestContainer`, `system_health.feature`, `CucumberIntegrationTest`, `IntegrationArchitectureTest`, `CucumberSpringConfiguration`, `ToggleableHealthTestConfiguration`, step definitions) executing against live Testcontainers PostgreSQL 18 + PostGIS.
5. Final gate: run `wsl ./gradlew check build`, run a second warm `wsl ./gradlew check` verifying configuration-cache reuse, confirm path portability and zero hardcoded secrets, and validate OpenSpec with `wsl openspec validate --all --strict --no-interactive`.
6. Rollback: standard revert in Git; because no production database exists yet, no downward SQL migration is required.

## Open Questions

- **In-force ADRs requiring supersession:** None (`ADR-0001`, `ADR-0002`, and `ADR-0003` remain valid and untouched). Note that `ADR-0004` and `ADR-0005` are still `Proposed` from the prior change and remain ready for acceptance at your discretion.
- **Exact `postgis/postgis:18-*` image tag:** Design targets `postgis/postgis:18-3.6-alpine`; confirm during apply whether Docker Hub serves that tag for `linux/amd64`, otherwise pin the latest `postgis/postgis:18-*` tag (e.g., Debian-based `18-3.6`).
- **Existing `IntegrationBootstrapTest.java` in `:integration`:** Replace with `CucumberIntegrationTest` and `IntegrationArchitectureTest` so `:integration` contains only Cucumber integration tests and ArchUnit restriction tests per `AGENTS.md` §5.
- **CI timeout / caching observation:** GitHub Actions `ubuntu-latest` will pull `postgis/postgis:18-*` during `./gradlew check build`; the existing 25-minute job timeout in `.github/workflows/ci.yml` provides ample margin without workflow edits in this change.
