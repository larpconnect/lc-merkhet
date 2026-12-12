# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Internal Management Port | `glossary/technical.md` | Isolated HTTP port hosting Actuator liveness and readiness probes. |
| LarpSync | `glossary/business.md` | Public `service` identifier returned in the `GET /api/v1/health` JSON payload. |
| Liveness Probe | `glossary/technical.md` | `/actuator/health/liveness` probe served on the internal management port. |
| Merkhet | `glossary/business.md` | Internal application name configured in `:app`. |
| Readiness Probe | `glossary/technical.md` | `/actuator/health/readiness` probe aggregating readiness state, `db`, and `postgis`. |
| Virtual Threads | `glossary/technical.md` | Spring Boot 4 concurrency feature enabled for request handling. |
