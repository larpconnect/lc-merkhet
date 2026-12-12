# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Ephemeral Credential | `glossary/technical.md` | Interim password auth replaced on `PostgisTestContainer` by ephemeral mTLS. |
| Ephemeral mTLS | `glossary/technical.md` | Runtime-generated zero-password mutual TLS authenticating `:app` and `:integration` to PostgreSQL 18. |
| Front Door Proxy | `glossary/technical.md` | HAProxy ingress container routing loopback traffic to `web-static` and `:app`. |
| Internal Management Port | `glossary/technical.md` | Port `8081` queried by HAProxy readiness checks for `app` and never exposed publicly. |
| LarpSync | `glossary/business.md` | Published web application served at `http://localhost:8080` through HAProxy. |
| Merkhet | `glossary/business.md` | Internal repository and backend application being containerized. |
| Readiness Probe | `glossary/technical.md` | `/actuator/health/readiness` endpoint checked by Docker and HAProxy before serving traffic. |
| Static Web Tier | `glossary/technical.md` | Read-only non-root `web-static` container serving compiled frontend assets and `security.txt`. |
| Walking Skeleton | `glossary/technical.md` | Initial three-change Milestone 1 slice completed by this change. |
