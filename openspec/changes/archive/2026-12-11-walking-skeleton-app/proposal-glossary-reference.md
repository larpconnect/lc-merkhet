# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Contract-First API | `glossary/technical.md` | Approach for defining `GET /api/v1/health` in OpenAPI 3.1 before generating Java and TypeScript code. |
| Domain Port | `glossary/technical.md` | Pure Java interfaces in `:domain` decoupling `:app` from `:persistence` JDBC queries. |
| Ephemeral Credential | `glossary/technical.md` | Runtime-generated password used by the PostgreSQL Testcontainers helper in `:test`. |
| Internal Management Port | `glossary/technical.md` | Separate HTTP port isolating Spring Actuator probes from public API traffic. |
| LarpSync | `glossary/business.md` | Public service name emitted by `GET /api/v1/health` and displayed by the SolidJS UI. |
| Liveness Probe | `glossary/technical.md` | Actuator probe exposed on the internal management port confirming process health. |
| Merkhet | `glossary/business.md` | Internal repository, Gradle workspace, and backend application name. |
| Module Composition Root | `glossary/technical.md` | Role of `:app` explicitly importing sibling Spring module configurations. |
| Module Configuration | `glossary/technical.md` | Single public Spring `@Configuration` class in `:persistence` exposing database adapters. |
| Readiness Probe | `glossary/technical.md` | Actuator probe exposed on the internal management port confirming database and PostGIS readiness. |
| Virtual Threads | `glossary/technical.md` | JVM threading model enabled on the Spring Boot 4.2 backend. |
