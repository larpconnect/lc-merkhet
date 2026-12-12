## Why

Both the twelve-module **Merkhet** Gradle build (`bootstrap-build-and-modules`) and the OpenAPI 3.1 + Flyway/PostGIS + Spring Boot 4.2 + SolidJS application (`walking-skeleton-app`) are implemented, yet running `docker compose up --build -d` fails because no `compose.yaml`, Dockerfiles, HAProxy configuration, or **Static Web Tier** exist yet, and `:integration` still authenticates to PostgreSQL with an interim password. Adding **`compose-runtime-and-e2e`** completes the three-change Milestone 1 **Walking Skeleton** so a single command boots the browser-facing **LarpSync** page backed by live PostgreSQL 18 + PostGIS over passwordless **Ephemeral mTLS**, verified both locally and in GitHub Actions.

## What Changes

- Add runtime-only **Ephemeral mTLS** provisioning (`infra/certs/generate-certs.sh` executed by an `alpine/openssl` `cert-init` container) that generates a fresh ECDSA P-256 CA plus separate PostgreSQL server and application client keypairs (converting the client key to PKCS#8 DER) into isolated RAM-backed tmpfs Compose volumes (`certs-postgres` and `certs-app`), immediately deletes the CA private key, and locks PostgreSQL 18 TCP access to TLS 1.3 client-certificate auth (`infra/postgres/pg_hba.conf` and `infra/postgres/pg_ident.conf`) with zero passwords.
- Add `.dockerignore` (blocking local secrets, keys, `.git`, Gradle caches, and `node_modules` from build contexts), multi-stage `docker/app.Dockerfile` (Java 25 JDK builder to read-only non-root Java 25 JRE runtime), and multi-stage `docker/web-static.Dockerfile` (Node 22 + pnpm 12.9.1 builder running OpenAPI type generation and Vite build to read-only non-root `nginx/nginx-unprivileged` serving `frontend/dist/`, SPA fallback routing, RFC 9116 `/.well-known/security.txt`, and `/healthz`).
- Add `infra/haproxy/haproxy.cfg` (**Front Door Proxy**, `haproxy:lts`) bound strictly to loopback (`127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}` over plain HTTP for local Milestone 1 use), routing `/api/*` to `app` (healthchecked against its **Internal Management Port** `8081` **Readiness Probe**), routing `/` and `/.well-known/security.txt` to `web-static` (healthchecked against `/healthz`), explicitly returning HTTP `404` for `/actuator` routes, and setting baseline security response headers.
- Add root `compose.yaml` orchestrating `cert-init`, `postgres` (`postgis/postgis:18-3.6-alpine` with persistent `pgdata` mounted at PostgreSQL 18's `/var/lib/postgresql` volume root), `app`, `web-static`, and `haproxy` on an internal bridge network with zero backing-service host ports exposed and zero passwords anywhere, accompanied by a secret-free `.env.example`.
- Upgrade `:integration`'s `PostgisTestContainer` (keeping Testcontainers strictly confined to `:integration`) from interim **Ephemeral Credential** password authentication to in-process runtime-generated **Ephemeral mTLS** (`sslmode=verify-full` + `cert` auth reusing `infra/postgres/pg_hba.conf` and `pg_ident.conf`), and add a Cucumber scenario in `integration/src/test/resources/features/system_health.feature` confirming plaintext TCP connections to PostgreSQL are rejected.
- Add a `compose-smoke` job to `.github/workflows/ci.yml` verifying `docker compose up --build -d`, container health, HAProxy routing (`/`, `/.well-known/security.txt`, `/api/v1/health`, denied `/actuator/health`), valid redacted JSON logs from `app`, plaintext TCP rejection on `postgres`, restart coherence (`docker compose down` followed by `up -d`), and guaranteed `docker compose down -v` cleanup.
- Update `README.md` to remove the pre-Compose status notice and document the live `docker compose up --build -d` / `down` / `down -v` workflow, `.env.example`, exposed loopback URL (`http://localhost:8080`), **Ephemeral mTLS** certificate lifecycle, and `compose-smoke` CI coverage.

### Out of Scope

- RabbitMQ, SeaweedFS, and Mailpit containers and their Actuator readiness probes (deferred to the follow-up `backing-services-infra` Milestone 1 change).
- The full 11-table multi-studio baseline Flyway migration (deferred to the follow-up `baseline-database-schema` Milestone 1 change).
- Public HTTPS termination on HAProxy, mTLS across the remaining HTTP/storage/broker hops (`HAProxy -> app`, `HAProxy -> web-static`), `step-ca`, live JVM certificate rotation via Spring Boot SSL Bundles (`reload-on-update: true`), stick-table rate limits, and HSTS/CSP hardening (deferred to Milestone 4).
- Archiving `walking-skeleton-app` (managed separately via `/openspec-archive-change`).

## Capabilities

### New Capabilities

- `ephemeral-database-mtls`: Runtime-only CA and leaf X.509 certificate generation into separated RAM-backed tmpfs mounts (discarding the CA private key immediately), strict PostgreSQL 18 TLS 1.3 `cert` client authentication via `pg_hba.conf` and `pg_ident.conf`, and passwordless `pgjdbc` `sslmode=verify-full` connectivity.
- `container-images-and-compose`: Build-context hygiene (`.dockerignore`), hardened read-only non-root multi-stage Dockerfiles for `:app` and `web-static` (`nginx/nginx-unprivileged` serving compiled **LarpSync** assets, `/.well-known/security.txt`, and `/healthz`), HAProxy **Front Door Proxy** configuration, root `compose.yaml`, and secret-free `.env.example`.
- `compose-ci-smoke-and-docs`: GitHub Actions `compose-smoke` verification job validating the booted Compose stack end to end (routing, health, JSON logs, plaintext DB rejection, restart coherence, teardown) and updated operational `README.md` documentation.

### Modified Capabilities

- `cucumber-testcontainers-harness`: Upgrade `:integration`'s `PostgisTestContainer` from password-based authentication to zero-password runtime-generated **Ephemeral mTLS** (`sslmode=verify-full` + `cert` auth) and verify plaintext PostgreSQL TCP rejection in Cucumber.

## Impact

- **Repository files added:** `.dockerignore`, `.env.example`, `compose.yaml`, `docker/app.Dockerfile`, `docker/web-static.Dockerfile`, `infra/certs/generate-certs.sh`, `infra/postgres/pg_hba.conf`, `infra/postgres/pg_ident.conf`, `infra/web-static/nginx.conf`, `infra/web-static/security.txt`, `infra/haproxy/haproxy.cfg`, and an integration-scoped ephemeral X.509 certificate generator helper under `integration/src/test/java/org/larpconnect/merkhet/integration/steps/`.
- **Repository files modified during apply:** `gradle/libs.versions.toml`, `parent/build.gradle.kts`, and `integration/build.gradle.kts` (adding BouncyCastle `bcpkix-jdk18on` solely to `:integration` `testImplementation` for pure-Java ephemeral test certificate generation, zero runtime or `:test` footprint), `integration/src/test/java/org/larpconnect/merkhet/integration/steps/PostgisTestContainer.java`, `integration/src/test/java/org/larpconnect/merkhet/integration/steps/SystemHealthSteps.java`, `integration/src/test/resources/features/system_health.feature`, `.github/workflows/ci.yml`, and `README.md`.
- **No production Java code changes required:** `app/src/main/resources/application.yaml` already reads `MERKHET_DB_URL` and `MERKHET_DB_USERNAME` with an empty-default `MERKHET_DB_PASSWORD`, so `pgjdbc` consumes `sslmode=verify-full&sslrootcert=...&sslcert=...&sslkey=...` directly from `MERKHET_DB_URL`.
- **External images required:** `eclipse-temurin:25-jdk`, `eclipse-temurin:25-jre-noble` (or Alpine equivalent verified during apply), `node:22-alpine`, `nginx/nginx-unprivileged:1.30-alpine`, `haproxy:lts`, `alpine/openssl`, and `postgis/postgis:18-3.6-alpine`.
- **Milestone completion unlocked:** Completes the runnable end-to-end Milestone 1 **Walking Skeleton** launchable via `docker compose up --build -d` at `http://localhost:8080`.
