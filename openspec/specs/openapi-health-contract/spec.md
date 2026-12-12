# openapi-health-contract Specification

## Purpose

Define and validate the authoritative OpenAPI 3.1 REST contract for the **LarpSync** public health endpoint in `:api` and generate aligned Java server interfaces/models and TypeScript contract definitions from that single file.

## Requirements

### Requirement: OpenAPI 3.1 contract specifies the public health endpoint
The `:api` module SHALL store the authoritative OpenAPI 3.1 specification at `api/src/main/resources/openapi/openapi.yaml` defining `GET /api/v1/health` with `application/json` responses for HTTP `200` (`status: "ok"`) and HTTP `503` (`status: "degraded"`), each carrying required `service`, `status`, and UTC ISO-8601 `serverTime` fields with `additionalProperties: false`.

#### Scenario: Health contract is validated during module checks
- **GIVEN** the committed OpenAPI 3.1 file at `api/src/main/resources/openapi/openapi.yaml`
- **WHEN** a contributor runs verification on `:api`
- **THEN** the OpenAPI validation task succeeds against the schema
- **AND** invalid schema edits cause `:api` verification to fail

### Requirement: Java server interfaces and models are generated into the api generated package
The `:api` build SHALL generate Spring Boot 4 and Jackson 3 compatible, interface-only Java API types and DTO models under `api/build/generated/sources/openapi` in `org.larpconnect.merkhet.api.generated.*` before compiling Java sources, without pulling legacy Jackson 2 nullable wrappers onto the classpath.

#### Scenario: Building the api module compiles generated server contracts under quality gates
- **GIVEN** a valid OpenAPI 3.1 specification in `:api`
- **WHEN** a contributor compiles and checks `:api`
- **THEN** generated `HealthApi` and response model bytecode are produced beneath `org.larpconnect.merkhet.api.generated`
- **AND** existing Spotless, Checkstyle, NullAway, SpotBugs, JaCoCo, and **Package-to-Module Parity** gates pass cleanly

### Requirement: TypeScript contract types are generated from the shared OpenAPI specification
The `:frontend` workspace SHALL generate TypeScript path and schema definitions at `frontend/src/generated/api.d.ts` directly from `api/src/main/resources/openapi/openapi.yaml` before linting, typechecking, testing, or bundling frontend code.

#### Scenario: OpenAPI spec change triggers TypeScript regeneration
- **GIVEN** `api/src/main/resources/openapi/openapi.yaml` is updated with a schema modification
- **WHEN** a contributor runs verification or builds `:frontend` through Gradle
- **THEN** Gradle re-runs the contract generation step before TypeScript compilation
- **AND** incompatible client code referencing removed or renamed fields fails typechecking
