# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Ephemeral Credential | `glossary/technical.md` | Interim Testcontainers password auth being replaced by ephemeral mTLS in `:integration`. |
| Ephemeral mTLS | `glossary/technical.md` | Zero-password runtime-generated TLS 1.3 mutual authentication across Compose and `:integration`. |
| Front Door Proxy | `glossary/technical.md` | HAProxy LTS container routing ingress traffic on loopback port `8080`. |
| Internal Management Port | `glossary/technical.md` | Port `8081` probed by HAProxy for `/actuator/health/readiness` and isolated from host binding. |
| IOSP-Lite | `glossary/technical.md` | Referenced when summarizing prior proposed ADR-0005. |
| LarpSync | `glossary/business.md` | Public frontend and `/api/v1/health` service name reached via HAProxy. |
| Merkhet | `glossary/business.md` | Internal backend service, container network, and deployment name. |
| Module Configuration | `glossary/technical.md` | Referenced when summarizing in-force ADR-0001. |
| Package-to-Module Parity | `glossary/technical.md` | Referenced when summarizing in-force ADR-0002. |
| Pure Factory Isolation | `glossary/technical.md` | Constraint governing `EphemeralMtlsCertificates` and `PostgisTestContainer` helper structure. |
| Static Web Tier | `glossary/technical.md` | Unprivileged read-only `nginx/nginx-unprivileged` container serving compiled frontend assets. |
| Version Catalog | `glossary/technical.md` | `gradle/libs.versions.toml` storing the `bcpkix-jdk18on` version for `:integration`. |
| Walking Skeleton | `glossary/technical.md` | Three-change Milestone 1 slice sequence completed by this design. |
