# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Contract-First API | `glossary/technical.md` | Pipeline driving Java and TypeScript generation from `api/src/main/resources/openapi/openapi.yaml`. |
| Domain Port | `glossary/technical.md` | Pure Java `DatabaseHealthCheck` and `PostGisReadinessCheck` interfaces in `:domain`. |
| Ephemeral Credential | `glossary/technical.md` | Interim `SecureRandom` password authenticating Testcontainers PostgreSQL 18 connections. |
| Internal Management Port | `glossary/technical.md` | Isolated Actuator port (`MERKHET_MANAGEMENT_PORT`) separate from public HTTP port `8080`. |
| IOSP-Lite | `glossary/technical.md` | Referenced when reviewing existing proposed ADR-0005. |
| LarpSync | `glossary/business.md` | Public name emitted in `GET /api/v1/health` and displayed in the SolidJS container. |
| Liveness Probe | `glossary/technical.md` | `/actuator/health/liveness` endpoint exposed on the internal management port. |
| Merkhet | `glossary/business.md` | Internal application, module namespace, and server container name. |
| Module Composition Root | `glossary/technical.md` | Role of `:app` importing all five library module configurations. |
| Module Configuration | `glossary/technical.md` | Single public Spring `@Configuration` class per library module (`PersistenceConfiguration`, etc.). |
| Package-to-Module Parity | `glossary/technical.md` | Invariant satisfied by placing all new and generated code under `org.larpconnect.merkhet.<module>..`. |
| Pure Factory Isolation | `glossary/technical.md` | Constraint motivating `HealthResponseFactory` and pure `@Bean` factory helpers. |
| Readiness Probe | `glossary/technical.md` | `/actuator/health/readiness` endpoint aggregating `readinessState`, `db`, and `postgis`. |
| Version Catalog | `glossary/technical.md` | `gradle/libs.versions.toml` holding all newly added Spring, OpenAPI, Testcontainers, and Cucumber coordinates. |
| Virtual Threads | `glossary/technical.md` | Enabled via `spring.threads.virtual.enabled: true` in `:app`. |
