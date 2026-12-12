# ephemeral-database-mtls Specification

## Purpose

Provision short-lived, runtime-generated **Ephemeral mTLS** credentials for internal PostgreSQL 18 connections using isolated RAM-backed mounts and strict TLS 1.3 client-certificate authentication so neither `compose.yaml` nor container environments carry database passwords.

## Requirements

### Requirement: Certificate bootstrap script issues isolated ephemeral X.509 credentials in memory
The `cert-init` service SHALL run `infra/certs/generate-certs.sh` on startup to wipe prior outputs, generate a fresh ephemeral ECDSA P-256 CA plus separate PostgreSQL server (`CN=postgres`, SANs `DNS:postgres,DNS:localhost,IP:127.0.0.1`, `serverAuth`) and client (`CN=merkhet`, `clientAuth`, unencrypted PKCS#8 DER `client.pk8`) credentials into isolated tmpfs-backed volumes (`certs-postgres` and `certs-app`), apply least-privilege ownership/modes, and delete the CA private key before exiting.

#### Scenario: Bootstrap isolates server and client private keys and removes CA key
- **GIVEN** the `cert-init` container executes `infra/certs/generate-certs.sh` during `docker compose up`
- **WHEN** `cert-init` exits successfully
- **THEN** `certs-postgres` holds `ca.crt`, `server.crt`, and mode `0600` `server.key` owned by UID/GID `70:70` without `client.pk8` or `ca.key`
- **AND** `certs-app` holds `ca.crt`, `client.crt`, and mode `0400` `client.pk8` owned by UID/GID `10001:10001` without `server.key` or `ca.key`

### Requirement: PostgreSQL enforces TLS 1.3 certificate authentication for all TCP connections
The `postgres` service SHALL mount read-only `infra/postgres/pg_hba.conf` and `infra/postgres/pg_ident.conf` and start with SSL enabled, `ssl_min_protocol_version=TLSv1.3`, and `hostssl all merkhet` `cert` rules for IPv4 and IPv6 so local Unix-socket entrypoint tooling works via `peer` mapping while every plaintext or password TCP connection is rejected.

#### Scenario: Plaintext TCP connection to PostgreSQL is rejected
- **GIVEN** the `postgres` service is running and healthy under `compose.yaml`
- **WHEN** a client attempts a TCP connection to `postgres:5432` with `sslmode=disable`
- **THEN** PostgreSQL refuses the connection due to missing TLS and matching `pg_hba.conf` entry

#### Scenario: Password-only TCP connection without a trusted client certificate is rejected
- **GIVEN** the `postgres` service is running with the mounted `pg_hba.conf`
- **WHEN** a client connects over TLS to `postgres:5432` without presenting a certificate signed by the current ephemeral CA for `CN=merkhet`
- **THEN** PostgreSQL rejects authentication

### Requirement: Backend authenticates to PostgreSQL via pgjdbc verify-full with zero password
The `app` service in `compose.yaml` SHALL connect to PostgreSQL using `MERKHET_DB_URL` with `sslmode=verify-full`, `sslrootcert=/certs/app/ca.crt`, `sslcert=/certs/app/client.crt`, `sslkey=/certs/app/client.pk8`, and `MERKHET_DB_USERNAME=merkhet`, with `MERKHET_DB_PASSWORD` unset and no committed credential files anywhere in the repository.

#### Scenario: Backend starts and executes Flyway without a database password
- **GIVEN** `cert-init` has completed and `postgres` is healthy
- **WHEN** the `app` service starts with no `MERKHET_DB_PASSWORD` variable set
- **THEN** `app` verifies the PostgreSQL server hostname and CA, authenticates with its client certificate, applies `V1__enable_postgis.sql`, and reports `UP` on `/actuator/health/readiness`
