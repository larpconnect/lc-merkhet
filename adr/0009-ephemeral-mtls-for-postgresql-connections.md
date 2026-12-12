# ADR-0009: Use Ephemeral TLS 1.3 mTLS and Native pgjdbc verify-full for PostgreSQL Connections

- Status: Proposed
- Date: 2026-12-11

## Context and Problem Statement

**Merkhet** prohibits checked-in passwords or secrets across local Compose runs and automated tests, and `DESIGN.md` targets mutual TLS across all internal container hops by Milestone 4. PostgreSQL JDBC (`pgjdbc`) does not auto-bind Spring Boot `spring.ssl.bundle` properties directly onto `spring.datasource`, while it natively supports `sslmode=verify-full` with PEM CA/client certificates and unencrypted PKCS#8 DER client keys (`.pk8`). We also committed in the `ADR-0008` follow-up to upgrade `:integration`'s `PostgisTestContainer` from interim **Ephemeral Credential** passwords to passwordless **Ephemeral mTLS**.

## Considered Options

- Generate fresh short-lived ECDSA P-256 CA and leaf certificates at runtime (`cert-init` via `alpine/openssl` writing to separate RAM-backed tmpfs volumes in Compose and destroying `ca.key` on exit; in-process BouncyCastle generation scoped exclusively to `:integration` `testImplementation`), enforce TLS 1.3 `hostssl ... cert` via `infra/postgres/pg_hba.conf` and `pg_ident.conf`, and connect via native `pgjdbc` `sslmode=verify-full` using `client.pk8` with no database password
- Introduce a custom static-backed `SSLSocketFactory` adapter wrapping Spring Boot `SslBundles` immediately in Milestone 1
- Allow unauthenticated PostgreSQL `trust` authentication over TCP or keep random per-run passwords in Compose and Testcontainers

## Decision Outcome

Chosen option: "Generate fresh short-lived ECDSA P-256 CA and leaf certificates at runtime (`cert-init` via `alpine/openssl` writing to separate RAM-backed tmpfs volumes in Compose and destroying `ca.key` on exit; in-process BouncyCastle generation scoped exclusively to `:integration` `testImplementation`), enforce TLS 1.3 `hostssl ... cert` via `infra/postgres/pg_hba.conf` and `pg_ident.conf`, and connect via native `pgjdbc` `sslmode=verify-full` using `client.pk8` with no database password", because it eliminates database passwords in both Docker Compose and integration tests, requires zero production Java code or global socket-factory state, isolates private keys strictly per consumer UID inside RAM, and enforces identical `pg_hba.conf` rules in Compose and `:integration`.

### Consequences

- Good, because zero database passwords or static private keys exist in version control, `.env`, Compose config, or test sources, and plaintext TCP connections to PostgreSQL are rejected.
- Good, because `certs-postgres` (`server.key` mode `0600`, UID `70:70`) and `certs-app` (`client.pk8` mode `0400`, UID `10001:10001`) stay isolated and read-only to their single consumer, with `ca.key` deleted immediately after signing.
- Bad, because live zero-downtime certificate rotation without recreating containers is not active yet (`pgjdbc` reads static files at connection creation time).
- Bad, because the official PostgreSQL Docker entrypoint still requires `POSTGRES_HOST_AUTH_METHOD=trust` in container metadata when `POSTGRES_PASSWORD` is unset, even though `-c hba_file=...` enforces `peer` locally and `hostssl ... cert` on TCP.
- Follow-up: Layer a live-reloading `SslBundles` `SSLSocketFactory` bridge (with `reload-on-update: true`) and CA rotation (e.g., `step-ca`) on top when implementing 6-hop internal mTLS in Milestone 4; confirm acceptance during review of `compose-runtime-and-e2e`.
