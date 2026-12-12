# backend-runtime-and-observability Specification

## Purpose

Provide the runnable Spring Boot 4.2 `:app` executable service for **Merkhet** with explicit narrowed module composition, **Virtual Threads**, secret-free 12-factor datasource settings, the public OpenAPI health endpoint, structured JSON logging with correlation IDs and redaction, and an isolated **Internal Management Port** for Actuator probes.

## Requirements

### Requirement: Executable application uses explicit composition, Virtual Threads, and secret-free config
The `:app` module SHALL build a runnable Spring Boot 4.2 executable JAR rooted at `org.larpconnect.merkhet.app.MerkhetApplication`, narrow `@SpringBootApplication` using `scanBasePackageClasses` scoped strictly to `:app`, explicitly import `MerkhetApplicationConfiguration`, enable **Virtual Threads**, and bind datasource URL, username, and password solely from environment variables with no embedded default credentials.

#### Scenario: Default application configuration contains no hardcoded passwords
- **GIVEN** the committed `app/src/main/resources/application.yaml`
- **WHEN** a contributor inspects the datasource settings
- **THEN** datasource URL, username, and password reference environment variables (`MERKHET_DB_URL`, `MERKHET_DB_USERNAME`, `MERKHET_DB_PASSWORD`) with empty defaults
- **AND** **Virtual Threads** are enabled via configuration

### Requirement: Public health endpoint implements the generated OpenAPI contract without leaking internals
The `:app` module SHALL expose `GET /api/v1/health` by implementing the generated `HealthApi` interface from `:api`, returning HTTP `200` with `{"service":"LarpSync","status":"ok","serverTime":"<UTC ISO-8601>"}` when `DatabaseHealthCheck` reports healthy and HTTP `503` with `{"service":"LarpSync","status":"degraded","serverTime":"<UTC ISO-8601>"}` otherwise, without exposing SQL errors, database versions, or stack traces.

#### Scenario: Healthy database yields HTTP 200 public status
- **GIVEN** the running service with `DatabaseHealthCheck` returning `true`
- **WHEN** a client requests `GET /api/v1/health`
- **THEN** the response returns HTTP `200` with content type `application/json`
- **AND** the JSON body contains only `service` equal to `"LarpSync"`, `status` equal to `"ok"`, and a valid UTC ISO-8601 `serverTime`

#### Scenario: Unhealthy database yields HTTP 503 degraded status without internal details
- **GIVEN** the running service with `DatabaseHealthCheck` returning `false`
- **WHEN** a client requests `GET /api/v1/health`
- **THEN** the response returns HTTP `503` with `status` equal to `"degraded"` and `service` equal to `"LarpSync"`
- **AND** the response body includes no database error message, version string, or stack trace

### Requirement: Actuator probes are isolated on the Internal Management Port
The application SHALL serve Spring Actuator health endpoints — including **Liveness Probe** (`/actuator/health/liveness`) and **Readiness Probe** (`/actuator/health/readiness`, comprising `readinessState`, `db`, and `postgis`) — exclusively on a dedicated **Internal Management Port** configured separately from the public HTTP port.

#### Scenario: Readiness reports up on management port and is absent on public port
- **GIVEN** the running service connected to a migrated PostgreSQL 18 database with PostGIS enabled
- **WHEN** an operator requests `/actuator/health/readiness` and `/actuator/health/liveness` on the **Internal Management Port**
- **THEN** both return HTTP `200` with status `UP` and readiness includes `db` and `postgis` components
- **AND** requesting `/actuator/health` on the public HTTP port does not expose Actuator health data (returns HTTP `404`)

### Requirement: Structured JSON console logs include correlation IDs and redact secrets
The application SHALL emit single-line structured JSON logs to `stdout` using a Jackson 3 compatible Logback configuration, bind a sanitized `X-Request-Id` header (or generated UUID when absent) to MDC `requestId` echoed on HTTP responses, and mask sensitive patterns matching bearer tokens, authorization headers, cookies, passwords, secrets, and opaque tokens.

#### Scenario: Incoming request without correlation header receives one in response and MDC
- **GIVEN** a running HTTP server configured with the correlation ID filter
- **WHEN** a client requests `GET /api/v1/health` without an `X-Request-Id` header
- **THEN** the response includes a non-empty `X-Request-Id` header
- **AND** MDC state is cleared once request handling completes

#### Scenario: Sensitive token text is redacted before log serialization
- **GIVEN** a log event message containing a bearer token or key-value secret assignment such as `password=...`
- **WHEN** the Logback JSON encoder formats the log record
- **THEN** valid JSON is emitted to the output stream
- **AND** the raw secret value is replaced with a redaction marker
