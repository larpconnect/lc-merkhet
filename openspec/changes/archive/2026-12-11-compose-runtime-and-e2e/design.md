## Context

Both prerequisite Milestone 1 **Walking Skeleton** changes are complete and synced to `openspec/specs/` (`8` durable capabilities):

- `bootstrap-build-and-modules` (archived at `../archive/2026-12-10-bootstrap-build-and-modules/`): Gradle `9.9.4` Kotlin DSL wrapper targeting Java 25 LTS, 12-module layout, centralized **Version Catalog**, and verification gates.
- `walking-skeleton-app` (complete, synced to `openspec/specs/`): OpenAPI 3.1 contract (`api/src/main/resources/openapi/openapi.yaml` defining `GET /api/v1/health`), generated Java server contracts in `:api`, Flyway `V1__enable_postgis.sql` + JDBC `SELECT 1` and PostGIS probes in `:persistence`, executable Spring Boot 4.2 `:app` with `application.yaml` reading `MERKHET_DB_URL` / `MERKHET_DB_USERNAME` / `MERKHET_DB_PASSWORD` (empty defaults) and isolated **Internal Management Port** `8081`, SolidJS + Vite + TypeScript `:frontend`, and `:integration`-scoped Cucumber-JVM 8.x + Testcontainers 2.x (`PostgisTestContainer` currently using interim **Ephemeral Credential** passwords).

### Prior ADR Audit (`adr/`)

All eight existing ADR files under `../../../adr/` were checked (none contain a `Supersedes` field):

- **In force (`Accepted`):**
  - `ADR-0001` (`../../../adr/0001-explicit-spring-module-configuration.md`): Spring Boot 4 with one explicit public **Module Configuration** class per library module, imported strictly by `:app`.
  - `ADR-0002` (`../../../adr/0002-multi-module-gradle-dag-layout.md`): Twelve-module acyclic Gradle layout with **Package-to-Module Parity**.
  - `ADR-0003` (`../../../adr/0003-centralize-versions-in-catalog-and-platforms.md`): Single **Version Catalog** feeding `build-logic`, `:parent`, and local `:bom`.
- **Under review (`Proposed`, not yet in force):**
  - `ADR-0004` (`../../../adr/0004-jspecify-and-nullaway-default-nullability.md`): JSpecify `@NullMarked` package contracts + NullAway.
  - `ADR-0005` (`../../../adr/0005-archunit-junit6-and-isolation-enforcement.md`): `archunit-junit6` structural checks and conservative **Pure Factory Isolation** vs. review-backed **IOSP-Lite**.
  - `ADR-0006` (`../../../adr/0006-java-openapi-server-codegen.md`): `org.openapi.generator` Spring Boot 4 / Jackson 3 server codegen in `:api`.
  - `ADR-0007` (`../../../adr/0007-typescript-openapi-client-codegen.md`): `openapi-typescript` + `openapi-fetch` frontend codegen in `:frontend`.
  - `ADR-0008` (`../../../adr/0008-cucumber-junit6-and-testcontainers-harness.md`): Cucumber-JVM 8 on JUnit 6 with Testcontainers 2 exclusively in `:integration` (explicitly noting a follow-up to upgrade `PostgisTestContainer` from password auth to **Ephemeral mTLS** in this change).

No accepted ADR requires supersession.

### Verified Environment & Image Facts

- Local inspection of `postgis/postgis:18-3.6-alpine` confirmed PostgreSQL `18.6`, PostGIS `3.6.4`, `PGDATA=/var/lib/postgresql/18/docker`, declared volume mountpoint **`/var/lib/postgresql`** (not legacy `/var/lib/postgresql/data`), and OS user `postgres` at **UID `70`, GID `70`**.
- The legacy Docker Hub namespace `nginxinc/nginx-unprivileged` is archived; active unprivileged Nginx Alpine images are published under **`nginx/nginx-unprivileged`** (e.g., `nginx/nginx-unprivileged:1.30-alpine`).
- PostgreSQL JDBC (`pgjdbc`) does not auto-bind Spring Boot `spring.ssl.bundle` properties directly onto `spring.datasource`; instead, `pgjdbc` natively supports `sslmode=verify-full` with PEM `sslrootcert` / `sslcert` and unencrypted PKCS#8 DER `sslkey` (`.pk8`) parameters directly on `MERKHET_DB_URL` with zero custom socket-factory global state and zero runtime production Java changes.
- `openspec-and-hygiene` in `.github/workflows/ci.yml` already runs `docker compose config --quiet` automatically when `compose.yaml` exists.

See `proposal.md` for motivation and scope, and `specs/*/spec.md` for normative requirements.

## Goals / Non-Goals

**Goals:**

- Make `docker compose up --build -d`, `docker compose down`, and `docker compose down -v` work out of the box from a fresh checkout with zero manual setup, zero passwords, and zero committed TLS keys.
- Enforce **Ephemeral mTLS** (TLS 1.3, `hostssl ... cert`, `sslmode=verify-full`) for PostgreSQL 18 both in Docker Compose (RAM-backed tmpfs volumes with CA private key destroyed post-signing) and in `:integration`'s `PostgisTestContainer`.
- Harden runtime containers (`app`, `web-static`, `haproxy`) with non-root execution, read-only root filesystems, explicit minimal writable `tmpfs` directories, least-privilege cert mounts, and `.dockerignore` build-context filtering.
- Keep all backing services (`postgres`, `app`, `web-static`, and port `8081`) off host interfaces, publishing only HAProxy on `127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}`.
- Add an automated `compose-smoke` job to `.github/workflows/ci.yml` verifying routing, health, JSON logs, plaintext PostgreSQL rejection, restart coherence, and guaranteed teardown, and update `README.md` to match the live stack.

**Non-Goals:**

- RabbitMQ, SeaweedFS, and Mailpit services (`backing-services-infra` change).
- Full 11-table multi-studio baseline Flyway migration (`baseline-database-schema` change).
- Public HTTPS certificates, mTLS on `haproxy -> app` and `haproxy -> web-static`, `step-ca`, or live JVM certificate reloading via a Spring Boot `SslBundles` `SSLSocketFactory` bridge (Milestone 4).
- Production Java source modifications inside `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, or `:app` (existing `application.yaml` already accepts `MERKHET_DB_URL` and empty `MERKHET_DB_PASSWORD`).

## Architecture Overview (Strict C4)

Diagrams use plain Mermaid `flowchart` and `sequenceDiagram` syntax following strict C4 element labels and boundaries. Component internals of `:app` are unchanged from `walking-skeleton-app` and are omitted here to avoid duplication; Deployment is introduced because container placement, networks, and mounted volumes are the core design surface of this change.

### Level 2: Container Diagram (Docker Compose Stack)

```mermaid
flowchart TB
  browser["User Browser [Person]: Opens LarpSync on localhost"]

  subgraph system["LarpSync / Merkhet Deployment [Software System]"]
    haproxy["Front Door Proxy [Container: HAProxy LTS]"]
    webstatic["Static Web Tier [Container: nginx/nginx-unprivileged 1.30-alpine]"]
    app["Merkhet Server Application [Container: Spring Boot 4.2, Java 25 JRE]"]
    postgres["Primary Database [Container: PostgreSQL 18.6 + PostGIS 3.6.4]"]
    certinit["Certificate Bootstrap [Container: alpine/openssl one-shot init]"]
  end

  browser -->|"GET / and GET /api/v1/health (HTTP, 127.0.0.1:8080)"| haproxy
  haproxy -->|"Routes / and /.well-known/security.txt; checks /healthz (HTTP:8080)"| webstatic
  haproxy -->|"Routes /api/* (HTTP:8080)"| app
  haproxy -->|"Checks /actuator/health/readiness (HTTP:8081)"| app
  app -->|"Flyway V1, SELECT 1, pg_extension check (JDBC over TLS 1.3 mTLS:5432)"| postgres
  certinit -.->|"Writes ephemeral server cert/key on startup, then exits"| postgres
  certinit -.->|"Writes ephemeral client cert/pk8 on startup, then exits"| app
```

- **Boundary:** Five containers cooperate under `compose.yaml`: four long-running runtime containers and one short-lived `cert-init` bootstrap container (`restart: "no"`).
- **Single ingress:** Only `haproxy` accepts host loopback HTTP traffic; `/actuator` and `/actuator/*` are explicitly denied with HTTP `404` at HAProxy in addition to living on `app`'s separate **Internal Management Port** (`8081`).
- **Passwordless DB link:** `app` authenticates to `postgres` strictly with a client certificate (`CN=merkhet`) over TLS 1.3 (`sslmode=verify-full`), with zero `MERKHET_DB_PASSWORD`.
- **Assumptions:** Plain HTTP on `127.0.0.1` is acceptable for local Milestone 1 evaluation; public HTTPS and remaining internal mTLS hops arrive in Milestone 4.
- **Open questions:** Whether an operator override variable for `security.txt` bind-mounting is needed now (default read-only file inside `web-static` suffices for Milestone 1 and can be overridden via a Compose override file).

### Deployment Diagram (Docker Host / Compose Topology)

```mermaid
flowchart TB
  hostclient["Host Loopback Client [Device: Browser or curl on 127.0.0.1]"]

  subgraph dockerhost["Docker Engine Host [Deployment Node: Linux / WSL2 / ubuntu-latest]"]
    subgraph net["merkhet-internal [Network: Private Docker bridge]"]
      haproxy["haproxy [Container: haproxy:lts, read-only rootfs, binds 127.0.0.1:MERKHET_PUBLIC_PORT->8080, internal monitor 127.0.0.1:8404]"]
      webstatic["web-static [Container: nginx/nginx-unprivileged:1.30-alpine, UID 101, read-only rootfs, tmpfs /tmp,/var/cache/nginx,/var/run]"]
      app["app [Container: eclipse-temurin:25-jre-alpine, UID 10001, read-only rootfs, tmpfs /tmp]"]
      postgres["postgres [Container: postgis/postgis:18-3.6-alpine, UID 70, TLS 1.3 cert auth]"]
      certinit["cert-init [Init Container: alpine/openssl, restart: no, drops ca.key before exit]"]
    end

    certpg[("certs-postgres [Volume: local tmpfs RAM 4m]")]
    certapp[("certs-app [Volume: local tmpfs RAM 4m]")]
    pgdata[("pgdata [Volume: persistent Docker named volume]")]
  end

  hostclient -->|"TCP 127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}"| haproxy
  haproxy -->|"HTTP :8080"| webstatic
  haproxy -->|"HTTP :8080 & readiness :8081"| app
  app -->|"TLS 1.3 mTLS :5432"| postgres
  certinit -->|"rw /certs/postgres"| certpg
  certinit -->|"rw /certs/app"| certapp
  postgres -->|"ro /certs/postgres (server.key 0600 70:70)"| certpg
  app -->|"ro /certs/app (client.pk8 0400 10001:10001)"| certapp
  postgres -->|"rw /var/lib/postgresql"| pgdata
```

- **Key isolation:** `certs-postgres` and `certs-app` are separate RAM-backed `tmpfs` named volumes mounted read-only into their sole consumer container; `app` never reads `server.key`, `postgres` never reads `client.pk8`, and neither container ever sees `ca.key`.
- **PostgreSQL 18 volume layout:** `pgdata` mounts at `/var/lib/postgresql` to honor PostgreSQL 18's `PGDATA=/var/lib/postgresql/18/docker` contract, preserving database files across `docker compose down` and clearing them on `docker compose down -v`.
- **Startup DAG:** `cert-init` completes with exit code `0` -> `postgres` starts and reports `healthy` (`pg_isready` over Unix socket) -> `app` starts, applies Flyway `V1`, and reports `healthy` (`/actuator/health/readiness` on `127.0.0.1:8081`) -> `haproxy` waits on both `app` (`healthy`) and `web-static` (`healthy`).
- **Read-only filesystems:** `app`, `web-static`, and `haproxy` run with `read_only: true`, restricting runtime writes strictly to mounted `tmpfs` scratch paths.
- **Assumptions:** Host kernel allows local `tmpfs` named volumes (standard on Linux CI and WSL2 Docker Engine).

### Dynamic Diagram: Startup Certificate Bootstrap and Public Request

```mermaid
sequenceDiagram
  participant Compose as Docker Compose
  participant Init as cert-init (alpine/openssl)
  participant PG as postgres (UID 70)
  participant App as app (UID 10001)
  participant Web as web-static (UID 101)
  participant Proxy as haproxy
  actor Browser as User Browser

  Compose->>Init: Run generate-certs.sh
  Init->>Init: Clear /certs/*; generate ECDSA P-256 CA, server, client (.pk8)
  Init->>Init: chmod/chown 70:70 (server.key 0600) & 10001:10001 (client.pk8 0400); delete ca.key
  Init-->>Compose: Exit 0 (service_completed_successfully)
  Compose->>PG: Start with ssl=on, TLSv1.3, pg_hba.conf, pg_ident.conf
  Compose->>Web: Start Nginx unprivileged serving dist/ and security.txt
  PG-->>Compose: Healthy (pg_isready via Unix socket)
  Compose->>App: Start with MERKHET_DB_URL (sslmode=verify-full, no password)
  App->>PG: TLS 1.3 handshake presenting client.crt (CN=merkhet)
  PG-->>App: Verified via ca.crt and cert auth; Flyway V1 succeeds
  App-->>Compose: Healthy (GET 127.0.0.1:8081/actuator/health/readiness -> 200)
  Web-->>Compose: Healthy (GET 127.0.0.1:8080/healthz -> 200)
  Compose->>Proxy: Start after app and web-static healthy
  Browser->>Proxy: GET http://127.0.0.1:8080/
  Proxy->>Web: GET /
  Web-->>Browser: 200 index.html (LarpSync SolidJS app)
  Browser->>Proxy: GET http://127.0.0.1:8080/api/v1/health
  Proxy->>App: GET /api/v1/health
  App->>PG: SELECT 1 (over mTLS)
  PG-->>App: 1
  App-->>Browser: 200 {"service":"LarpSync","status":"ok","serverTime":"..."}
```

- **Restart behavior:** Running `docker compose down` and `docker compose up -d` replays `cert-init` so fresh matching leaf certificates are populated before `postgres` and `app` boot against the preserved `pgdata` volume.
- **No runtime network calls:** `cert-init` uses `alpine/openssl`, avoiding `apk add` network dependencies on startup once pulled.

## Decisions

1. **RAM-backed Ephemeral mTLS with native `pgjdbc` PKCS#8 `verify-full` (no `SslBundles` bridge yet):**
   - *Choice:* Generate fresh 7-day ECDSA P-256 certificates in `infra/certs/generate-certs.sh` via `alpine/openssl` (`entrypoint: ["/bin/sh", "/usr/local/bin/generate-certs.sh"]`, overwriting the image's default `openssl` entrypoint), placing `ca.crt`, `server.crt`, and `server.key` (`0600`, `70:70`) in `certs-postgres` and `ca.crt`, `client.crt`, and unencrypted PKCS#8 DER `client.pk8` (`0400`, `10001:10001`) in `certs-app` (both Docker `local` volumes with `type=tmpfs,device=tmpfs,o=size=4m`), removing `/tmp/work` (containing `ca.key` and PEM `client.key`) on exit via an `EXIT` trap. Connect `app` with `MERKHET_DB_URL=jdbc:postgresql://postgres:5432/merkhet?sslmode=verify-full&sslrootcert=/certs/app/ca.crt&sslcert=/certs/app/client.crt&sslkey=/certs/app/client.pk8` and `MERKHET_DB_USERNAME=merkhet` (`MERKHET_DB_PASSWORD` unset).
   - *Rationale:* Achieves zero-password TLS 1.3 mutual authentication using `pgjdbc`'s native, well-tested PEM/PKCS#8 DER support without writing custom static-context `SSLSocketFactory` plumbing or touching production Java modules. Keeps private keys exclusively in RAM, enforces strict key separation between containers, and deletes the signing key immediately.
   - *Alternatives considered:* Custom Spring Boot `SslBundles` `SSLSocketFactory` now (requires a static/registry indirection for `pgjdbc` and adds live-rotation machinery before Milestone 4 has a rotating CA); `POSTGRES_HOST_AUTH_METHOD=trust` on TCP (violates strict zero-unauthenticated-TCP posture and defers all TLS wiring); runtime-generated random `.env` password (weaker than Option A mTLS already selected during exploration).

2. **PostgreSQL 18 `pg_hba.conf` + `pg_ident.conf` via explicit server arguments:**
   - *Choice:* Commit `infra/postgres/pg_hba.conf`:
     ```text
     local   all   postgres            peer
     local   all   merkhet             peer map=localmap
     hostssl all   merkhet   0.0.0.0/0 cert
     hostssl all   merkhet   ::/0      cert
     ```
     and `infra/postgres/pg_ident.conf`:
     ```text
     localmap  postgres  merkhet
     ```
     Mount both read-only under `/etc/postgresql/` and pass `-c ssl=on -c ssl_cert_file=/certs/postgres/server.crt -c ssl_key_file=/certs/postgres/server.key -c ssl_ca_file=/certs/postgres/ca.crt -c ssl_min_protocol_version=TLSv1.3 -c hba_file=/etc/postgresql/pg_hba.conf -c ident_file=/etc/postgresql/pg_ident.conf` on `postgres`'s `command:`. Keep `POSTGRES_HOST_AUTH_METHOD=trust` solely to satisfy the upstream Docker entrypoint guard when `POSTGRES_PASSWORD` is intentionally unset.
   - *Rationale:* Mapping OS user `postgres` (UID `70`) to DB role `merkhet` via `pg_ident.conf` allows first-boot `docker-entrypoint.sh` socket initialization to succeed cleanly even when `hba_file` overrides default `pg_hba.conf`, and passing flags on `command:` guarantees SSL and `cert` auth stay enforced across restarts against an existing `pgdata` volume (when `/docker-entrypoint-initdb.d/` is skipped).
   - *Alternatives considered:* Rewriting `$PGDATA/pg_hba.conf` inside `/docker-entrypoint-initdb.d/` (fragile on config updates across existing volumes); allowing `local all all trust` (broader than needed when `peer` + `localmap` suffices).

3. **Unprivileged Nginx (`nginx/nginx-unprivileged:1.30-alpine`) for `web-static`:**
   - *Choice:* Build `:frontend` inside `docker/web-static.Dockerfile` (`node:22-alpine` installing `pnpm@12.9.1`, copying `api/src/main/resources/openapi/openapi.yaml` and `frontend/`, running `pnpm install --frozen-lockfile`, `pnpm run generate:api`, and `pnpm run build`) and copy `dist/` into `nginx/nginx-unprivileged:1.30-alpine` (non-root UID `101`, port `8080`). Include `infra/web-static/nginx.conf` (SPA fallback `try_files $uri $uri/ /index.html;`, `Cache-Control: public, max-age=31536000, immutable` on `/assets/`, `Cache-Control: no-cache` on `/index.html`, exact `/.well-known/security.txt` as `text/plain; charset=utf-8`, `/healthz` returning `200`, `server_tokens off;`) and an RFC 9116 placeholder `infra/web-static/security.txt`.
   - *Rationale:* Uses the active official unprivileged Nginx namespace (replacing archived `nginxinc/nginx-unprivileged`), stays tiny, requires zero writable root filesystem paths beyond tmpfs `/tmp`, `/var/cache/nginx`, and `/var/run`, and includes BusyBox `wget` for clean container healthchecks.
   - *Alternatives considered:* `caddy:alpine` with `auto_https off` (also solid, slightly larger binary and defaults to an admin API listener that must be disabled); serving SolidJS static files from Spring Boot's JVM (contradicts `DESIGN.md`'s separate static web tier).

4. **Multi-stage `docker/app.Dockerfile` with non-root UID `10001`:**
   - *Choice:* Stage 1 uses `eclipse-temurin:25-jdk` (glibc-based JDK 25 for reliable Gradle/Error Prone/OpenAPI plugin execution), copying wrapper, catalog, `build-logic/`, `config/`, and subproject `build.gradle.kts` files before source trees to preserve layer caching, then runs `./gradlew :app:bootJar -x test` so Gradle compiles `:app` without exporting build caches into the final stage (renaming the single non-plain executable archive to `/workspace/app.jar`). Stage 2 uses `eclipse-temurin:25-jre-alpine` (with dedicated `addgroup -g 10001 merkhet && adduser -u 10001 -G merkhet -D -H merkhet`), copies only `/workspace/app.jar`, runs as `USER 10001:10001`, sets `EXPOSE 8080 8081`, and uses BusyBox `wget -qO- http://127.0.0.1:8081/actuator/health/readiness` in the `compose.yaml` healthcheck.
   - *Rationale:* Final image contains only JRE 25 + executable JAR (no JDK, source files, or Gradle caches), matches `cert-init`'s `10001:10001` ownership on `client.pk8`, and supports `read_only: true` with `tmpfs: [/tmp]`.
   - *Note:* If ECDSA/TLS 1.3 or Snappy/native libraries inside future milestones ever need glibc, switching Stage 2 from `25-jre-alpine` to `25-jre-noble` is a one-line change (verify Stage 2 executes `app.jar` cleanly against PostgreSQL 18 TLS 1.3 during apply).

5. **HAProxy `haproxy:lts` Front Door Proxy with isolated loopback monitor listener:**
   - *Choice:* Bind public frontend `http_in` to `:8080` (published exclusively to `127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}:8080` in `compose.yaml`). Explicitly reject `path_beg /actuator` with `http-request return status 404 content-type text/plain string "Not Found"`. Route `path_beg /api/` or `path /api` to backend `merkhet_app` (`option httpchk GET /actuator/health/readiness`, `http-check expect status 200`, `server app app:8080 check port 8081 inter 5s fall 3 rise 1`). Route all other traffic (including `/` and `/.well-known/security.txt`) to backend `merkhet_web_static` (`option httpchk GET /healthz`, `http-check expect status 200`, `server web-static web-static:8080 check inter 5s fall 3 rise 1`). Add forwarding headers (`X-Forwarded-Proto`, `X-Forwarded-Host`, `option forwardfor`) and defensive response headers (`X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY`). Define a dedicated `frontend healthz` bound strictly to `127.0.0.1:8404` with `monitor-uri /healthz` for the Compose healthcheck via Bash `/dev/tcp/127.0.0.1/8404` (avoiding installing extra packages into `haproxy:lts` and keeping the proxy's own monitor endpoint unreachable from port `8080`). Include `default-server init-addr last,libc,none` with Docker DNS awareness if needed so HAProxy resolves container names cleanly across container recreation.
   - *Rationale:* Mirrors `DESIGN.md`'s single-domain ingress routing (`/` -> `web-static`, `/api/*` -> `app`) with zero CORS complexity and defense-in-depth blocking of `/actuator`.
   - *Alternatives considered:* Publishing `web-static` and `app` on separate localhost ports (breaks same-origin contract and diverges from production topology).

6. **Pure-Java Ephemeral mTLS upgrade for `:integration`'s `PostgisTestContainer`:**
   - *Choice:* Add `org.bouncycastle:bcpkix-jdk18on` (latest stable `1.8x`, also pulling `bcprov-jdk18on`) in `gradle/libs.versions.toml`, constrained in `parent/build.gradle.kts`, and attached **solely** to `integration/build.gradle.kts` `testImplementation` (zero footprint in production modules or `:test`; Testcontainers stays strictly inside `:integration`). Add `integration/src/test/java/org/larpconnect/merkhet/integration/steps/EphemeralMtlsCertificates.java` generating a throwaway ECDSA P-256 CA, server cert (`CN=postgres`, SANs `DNS:postgres`, `DNS:localhost`, `IP:127.0.0.1`, plus Testcontainers `getHost()` if distinct, `serverAuth`), and client cert (`CN=merkhet`, `clientAuth`, PKCS#8 DER `client.pk8`) into a `Files.createTempDirectory("merkhet-it-mtls-")` cleaned via a JVM shutdown hook (never persisting `ca.key` to disk). Update `PostgisTestContainer` to copy `ca.crt`, `server.crt`, `server.key` (`0600`), `infra/postgres/pg_hba.conf`, and `infra/postgres/pg_ident.conf` via Testcontainers `Transferable.of(...)` / `MountableFile`, start via a short entrypoint wrapper setting `chown 70:70` and `chmod 0600` on `/certs/postgres/server.key` before `exec docker-entrypoint.sh postgres -c ssl=on ...`, set `POSTGRES_HOST_AUTH_METHOD=trust` with empty password (zero static passwords!), wait for PostgreSQL's second `"database system is ready to accept connections"` log line (plus TLS connectability), and register `spring.datasource.url` with `sslmode=verify-full&sslrootcert=...&sslcert=...&sslkey=...` and empty `spring.datasource.password`. Expose `plaintextJdbcUrl()` (with `sslmode=disable`) for the new Cucumber scenario proving plaintext TCP connections are rejected. Retain `EphemeralCredentials` in `:test` untouched for non-database runtime secrets in future changes.
   - *Rationale:* Eliminates even interim test passwords on PostgreSQL, keeps `:integration` immune to host UID `chown` permission errors on WSL2/Linux, requires no external `openssl` binary during Gradle runs, directly reuses the committed `infra/postgres/pg_hba.conf` and `pg_ident.conf` files under real Testcontainers execution, and keeps `org.testcontainers..` 100% isolated inside `:integration`.
   - *Alternatives considered:* Invoking host `openssl` via `ProcessBuilder` from Java tests (adds brittle external CLI and temp-config flag coupling across platforms); keeping password auth in `:integration` (leaves `pg_hba.conf` / `pg_ident.conf` and `pgjdbc` mTLS untested by Cucumber).

7. **Git line endings for shell scripts (`.gitattributes`):**
   - *Choice:* Ensure `infra/certs/generate-certs.sh` is written with LF line endings and add a minimal `.gitattributes` entry (`*.sh text eol=lf` and `gradlew text eol=lf`) so checkouts on Windows with `core.autocrlf=true` never break Linux container execution of `generate-certs.sh` or `gradlew`.
   - *Rationale:* Prevents `/bin/sh: ... not found` CRLF bugs when bind-mounting `./infra/certs/generate-certs.sh` into `alpine/openssl` from Windows.

8. **CI `compose-smoke` job and `README.md` update:**
   - *Choice:* Add `compose-smoke` to `.github/workflows/ci.yml` (`runs-on: ubuntu-latest`, `timeout-minutes: 25`, `permissions: contents: read`), running `docker compose up --build -d --wait`, verifying `/`, `/.well-known/security.txt`, `/api/v1/health` (`200`, `service == "LarpSync"`, `status == "ok"`, `serverTime` string), and `/actuator/health` (`404`), validating every non-empty line of `docker compose logs --no-log-prefix app` parses as JSON (`jq -e .`) and does not contain raw PEM header markers (`BEGIN PRIVATE KEY`), running an ephemeral PostgreSQL plaintext probe via `docker compose exec -T postgres psql "host=127.0.0.1 port=5432 dbname=merkhet user=merkhet sslmode=disable" -c "SELECT 1"` expecting non-zero failure, verifying `docker compose down` followed by `docker compose up -d --wait` succeeds against the preserved `pgdata` volume with fresh tmpfs certs, printing container logs on failure, and running `docker compose down -v --remove-orphans` under `if: always()`. Update `README.md` to remove the obsolete pre-Compose callout and reflect the live stack, `.env.example`, `http://localhost:8080`, RAM-backed **Ephemeral mTLS**, and `compose-smoke` job.
   - *Rationale:* Exercises the full built container graph identically to how a developer launches it locally and cleans up unconditionally.

9. **Planned durable ADRs (authored in Step 6, one decision per file):**
   - `../../../adr/0009-ephemeral-mtls-for-postgresql-connections.md` (`Proposed`)
   - `../../../adr/0010-nginx-unprivileged-for-web-static.md` (`Proposed`)

## Risks / Trade-offs

- **[`haproxy:lts` healthcheck binary availability] ->** Minimal `haproxy:lts` Debian images may lack `curl`, `wget`, or Bash `/dev/tcp` depending on upstream tag packaging. *Mitigation:* Verify the exact healthcheck probe command live against the running `haproxy:lts` container during apply (falling back to HAProxy's built-in `haproxy -c` or a small POSIX tool confirmed present inside the image; avoid adding `apt-get` bloat unless needed).
- **[`docker compose up --build` `tmpfs` named-volume quirk on some Docker drivers] ->** Certain rootless/Docker Desktop configurations handle `o: size=4m` or non-empty tmpfs permissions subtly when `cert-init` writes as root and `postgres`/`app` mount `:ro`. *Mitigation:* Verify live under WSL2 Docker Engine `29.1.3` during apply for both initial cold boot (`down -v` + `up --build -d --wait`) and warm restart (`down` + `up -d --wait`), confirming `server.key` is `0600` (`70:70`) and `client.pk8` is `0400` (`10001:10001`).
- **[`alpine/openssl` shell utilities / `generate-certs.sh` portability] ->** `alpine/openssl` omits GNU coreutils flags (BusyBox `rm`, `chmod`, `chown`, `mktemp`). *Mitigation:* Write `infra/certs/generate-certs.sh` in strict POSIX `/bin/sh` (`set -eu`) using only OpenSSL 3 and BusyBox-compatible flags, with an `EXIT` trap deleting the working temp directory containing `ca.key`.
- **[PostgreSQL 18 `pg_ident.conf` interaction with `docker-entrypoint.sh` `initdb`] ->** First-boot `docker-entrypoint.sh` spawns a temporary local socket server using user `postgres` (UID `70`) against role `merkhet`. *Mitigation:* Mount `pg_ident.conf` (`localmap postgres merkhet`) alongside `pg_hba.conf` (`local all merkhet peer map=localmap`, `local all postgres peer`) and verify fresh empty-volume initialization both in Compose and in `PostgisTestContainer`.
- **[`Pure Factory Isolation` & Checkstyle/NullAway in `:integration`'s `EphemeralMtlsCertificates.java`] ->** `:integration` applies `merkhet.java-conventions`, so `EphemeralMtlsCertificates` and `PostgisTestContainer` must satisfy `@NullMarked`, Google Java Format, Checkstyle (<= 50 SLOC per method, cyclomatic <= 10, NPath <= 200), SpotBugs, and `ArchitectureRules.pureFactoryIsolation()`. *Mitigation:* Structure `EphemeralMtlsCertificates` into small, focused pure factory methods returning builders/holders, matching the repository's existing style in `PostgisTestContainer`.
- **[`bcpkix-jdk18on` JAR signature or ECDSA OID edge case with `pgjdbc`] ->** `pgjdbc` requires unencrypted PKCS#8 DER encoding (`PrivateKey.getEncoded()` on Java EC `PrivateKey` already yields PKCS#8 DER!). *Mitigation:* Write `clientKeyPair.getPrivate().getEncoded()` directly to `client.pk8` (verifying format = `"PKCS#8"`) and verify live TLS 1.3 handshake against `postgis/postgis:18-3.6-alpine` via `wsl ./gradlew :integration:check`.
- **[`IntegrationArchitectureTest` class-restriction check] ->** `IntegrationArchitectureTest` asserts `:integration` contains only Cucumber and ArchUnit test classes. *Mitigation:* Place `EphemeralMtlsCertificates` (non-test helper with no `@Test` annotations) inside `org.larpconnect.merkhet.integration.steps` alongside `PostgisTestContainer` and verify `IntegrationArchitectureTest` still passes with zero rule relaxations.
- **[ECDSA vs. RSA `keyUsage` in strict OpenSSL 3 / TLS 1.3] ->** In TLS 1.3 with ECDSA P-256 leaf certs, `keyUsage = critical, digitalSignature` (omitting `keyEncipherment`, which is RSA-specific) is RFC-compliant and accepted cleanly by OpenSSL 3 and Java 25 JSSE. *Mitigation:* Use `keyUsage = critical, digitalSignature` for ECDSA server and client leaf certs, and `basicConstraints = critical, CA:TRUE, pathlen:0` + `keyUsage = critical, keyCertSign, cRLSign` for the ephemeral root CA.
- **[`:app` `bootJar` resolution in `docker/app.Dockerfile`] ->** `app/build/libs/` contains both `app-<version>.jar` and `app-<version>-plain.jar`. *Mitigation:* Copy specifically `app/build/libs/app-*[!n].jar` or copy via an explicit shell step inside the builder stage renaming the single non-plain jar to `/workspace/app.jar` so the `COPY --from=builder` step is unambiguous across version bumps.
- **[Cold `docker compose up --build` time inside Docker Desktop/WSL and CI] ->** Compiling `:app:bootJar` downloads Gradle dependencies into the Docker BuildKit cache on the first build. *Mitigation:* Copy Gradle metadata/build scripts before Java sources for strong layer caching, enable `.dockerignore`, and use BuildKit `--mount=type=cache` only if syntax header `# syntax=docker/dockerfile:1` works cleanly without offline restrictions (otherwise clean layered `COPY` works universally on every Compose v2 daemon).

## Migration Plan

1. Add sequential root catalog/platform entry for `bcpkix-jdk18on` (`gradle/libs.versions.toml`, `parent/build.gradle.kts`) and `.gitattributes` (LF enforcement for `*.sh` / `gradlew`).
2. Author independent infrastructure slices in parallel: `.dockerignore` + `.env.example`, `infra/certs/generate-certs.sh`, `infra/postgres/{pg_hba.conf,pg_ident.conf}`, `infra/web-static/{nginx.conf,security.txt}` + `docker/web-static.Dockerfile`, `docker/app.Dockerfile`, and `infra/haproxy/haproxy.cfg`.
3. Wire root `compose.yaml` tying those files together.
4. In parallel with `compose.yaml` Docker build slices, upgrade `:integration` (`integration/build.gradle.kts`, `EphemeralMtlsCertificates.java`, `PostgisTestContainer.java`, `SystemHealthSteps.java`, `system_health.feature`) to reuse `infra/postgres/{pg_hba.conf,pg_ident.conf}` with pure-Java **Ephemeral mTLS**.
5. Update `.github/workflows/ci.yml` (`compose-smoke` job) and `README.md`.
6. Verify end to end: `wsl docker compose config --quiet`, cold `wsl docker compose up --build -d --wait`, HTTP/JSON-log/plaintext-DB checks, restart `wsl docker compose down` + `up -d --wait`, cleanup `wsl docker compose down -v`, `wsl ./gradlew check build` + warm `wsl ./gradlew check`, path-portability scan, and `wsl openspec validate --all --strict --no-interactive`.
7. Rollback: standard `git revert` (note existing local `pgdata` volumes can be discarded with `docker compose down -v`).

## Open Questions

- **In-force ADRs requiring supersession:** None (`ADR-0001`–`ADR-0003` remain valid and untouched). Prior `Proposed` ADRs `0004`–`0008` remain untouched for user sign-off (`ADR-0009` fulfills the **Ephemeral mTLS** follow-up recorded in `ADR-0008`).
- **`security.txt` contact metadata:** `infra/web-static/security.txt` will ship a clearly marked RFC 9116 placeholder contact (`mailto:security@example.invalid` and a future `Expires:` timestamp); confirm or substitute your preferred LarpConnect security contact address during review or Milestone 4 hardening.
- **Public port default (`MERKHET_PUBLIC_PORT`):** Defaults to `127.0.0.1:8080` so `http://localhost:8080` matches standard conventions without elevated privileges; override via a local gitignored `.env` if port `8080` is occupied on your machine.
- **Existing `walking-skeleton-app` change folder:** Remains active (already synced to `openspec/specs/`); can be archived independently before or after applying `compose-runtime-and-e2e`.
