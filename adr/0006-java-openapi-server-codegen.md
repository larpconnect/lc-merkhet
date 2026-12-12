# ADR-0006: Generate Spring Boot 4 Java Server Contracts with openapi-generator

- Status: Proposed
- Date: 2026-12-10

## Context and Problem Statement

**Merkhet** follows a **Contract-First API** workflow anchored at `api/src/main/resources/openapi/openapi.yaml` (OpenAPI 3.1), targeting Spring Boot 4.2, Jackson 3 (`tools.jackson`), Jakarta EE 11, and strict **Package-to-Module Parity** under `org.larpconnect.merkhet.api`. We need one Gradle code-generation toolchain for server interfaces and models that integrates cleanly with existing `build/generated/**` and `*.generated.*` quality-gate exclusions without leaking legacy Jackson 2 artifacts.

## Considered Options

- `org.openapi.generator` Gradle plugin (`7.28+`, `spring` generator with `useSpringBoot4=true`, `useJackson3=true`, `useJakartaEe=true`, `interfaceOnly=true`, `skipDefaultInterface=true`, `openApiNullable=false`, `annotationLibrary=none`, `documentationProvider=none`) emitting into `org.larpconnect.merkhet.api.generated.*` under `api/build/generated/sources/openapi`
- `openapi-processor-spring` mapping OpenAPI specs to Java interfaces via custom mapping YAML
- Hand-writing Spring MVC interfaces and DTO records validated only by runtime contract tests

## Decision Outcome

Chosen option: "`org.openapi.generator` Gradle plugin (`7.28+`, `spring` generator with `useSpringBoot4=true`, `useJackson3=true`, `useJakartaEe=true`, `interfaceOnly=true`, `skipDefaultInterface=true`, `openApiNullable=false`, `annotationLibrary=none`, `documentationProvider=none`) emitting into `org.larpconnect.merkhet.api.generated.*` under `api/build/generated/sources/openapi`", because it ships built-in OpenAPI validation (`openApiValidate`) plus native Spring Boot 4 and Jackson 3 template flags while aligning directly with `:api`'s existing generated-code exclusions.

### Consequences

- Good, because server controller signatures in `:app` fail to compile whenever they drift from `openapi.yaml`.
- Good, because disabling Swagger annotations and `openApiNullable` keeps unnecessary annotation artifacts and legacy Jackson 2 `jackson-databind-nullable` off the classpath.
- Good, because keeping generated packages inside `org.larpconnect.merkhet.api.generated.*` preserves **Package-to-Module Parity** without duplicating Spotless, Checkstyle, NullAway, SpotBugs, or JaCoCo filters.
- Bad, because future PATCH endpoints requiring explicit omit-versus-`null` semantics will need a Jackson 3 compatible nullable wrapper choice recorded when introduced.
- Bad, because `openapi-generator` Gradle tasks must be wired lazily and checked against Gradle configuration caching on plugin upgrades.
- Follow-up: Prefer `useRecords=true` where compatible with the resolved `7.x` Spring Boot 4 / Jackson 3 templates; confirm acceptance during review of `walking-skeleton-app`.
