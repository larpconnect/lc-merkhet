# LarpSync (`lc-merkhet`)

**LarpSync** (internal codename **Merkhet**) is an open-source, self-hostable web platform for running live schedules, offline site info, and tiered safety alerts during weekend larps.

For architectural details, milestones, and contributor rules, see:

- [DESIGN.md](DESIGN.md) — system architecture, security policy, and Milestone 1–4 roadmap
- [AGENTS.md](AGENTS.md) — architectural invariants, code quality gates, and testing standards
- [adr/](adr/) — accepted and proposed Architecture Decision Records
- [openspec/](openspec/) — active OpenSpec changes, capabilities, and the `intent-driven` schema
- [glossary/](glossary/) — [business](glossary/business.md) and [technical](glossary/technical.md) glossaries

---

## Prerequisites

- **Java 25 LTS** (discovered automatically by Gradle toolchains; the Gradle `9.9.4` wrapper also runs cleanly when your host default JVM is Java 26)
- **Node.js 22+** and **pnpm 12.9+** (pinned in [frontend/package.json](frontend/package.json))
- **Docker** and **Docker Compose v2** (for running the containerized stack and Testcontainers integration tests)
- **OpenSpec CLI 2.x** (`npm install -g @fission-ai/openspec@2`) for validating schemas and specs

> **Windows developers:** Run Gradle, Docker, pnpm, and OpenSpec commands inside WSL2 (for example, `wsl ./gradlew check build`). Always use the Linux wrapper `./gradlew` inside WSL rather than `gradlew.bat`.

---

## Testing & Verification

The repository uses Gradle (Kotlin DSL) with the Gradle daemon and configuration cache enabled by default in [gradle.properties](gradle.properties). Avoid passing `--no-daemon` unless diagnosing a specific daemon issue.

### Full Verification and Build

Runs Spotless formatting checks, Checkstyle source/complexity limits, Error Prone + NullAway (`@NullMarked` JSpecify null-safety), SpotBugs, JUnit 6 unit and ArchUnit tests, JaCoCo coverage gates (85% line / 90% branch), and the `:frontend` pnpm `lint`, `typecheck`, `test`, and `build` tasks:

```bash
./gradlew check build
```

From Windows PowerShell via WSL:

```powershell
wsl ./gradlew check build
```

### Common Targeted Commands

```bash
# List all registered modules
./gradlew projects

# Run all Java unit and ArchUnit tests
./gradlew test

# Verify a single module (for example :app, :domain, :test, :integration, or :frontend)
./gradlew :app:check
./gradlew :integration:check
./gradlew :frontend:check

# Check or apply Google Java Format (100-char line wrap)
./gradlew spotlessCheck
./gradlew spotlessApply

# Validate OpenSpec schema and active change/spec files
openspec schema validate
openspec validate --all --strict
```

---

## Running with Docker Compose

Merkhet keeps **zero passwords, tokens, or private keys checked into version control**. Internal PostgreSQL authentication uses runtime-generated **Ephemeral mTLS**, and optional local overrides live in a gitignored `.env` file copied from [.env.example](.env.example).

### Configuration (`.env.example`)

Copy [.env.example](.env.example) to `.env` (gitignored) if you want to override the loopback HTTP port (`MERKHET_PUBLIC_PORT`, default `8080`):

```bash
cp .env.example .env
```

`.env.example` contains **zero secrets or passwords** — only `MERKHET_PUBLIC_PORT=8080`.

### Start and Inspect the Stack

Build images and start all services (`certs-anchor`, `cert-init`, `postgres`, `app`, `web-static`, and `haproxy`) in the foreground with streaming logs:

```bash
docker compose up --build
```

Start in detached (background) mode and check container health or follow logs:

```bash
docker compose up --build -d
docker compose ps
docker compose logs -f
```

Once healthy, the stack is served exclusively on the loopback address **`http://localhost:8080`** (or `http://127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}`):

| Route | Exposure & Behavior | Upstream Target |
| --- | --- | --- |
| `/` (and SPA routes) | HTTP `200`, SolidJS PWA served by [web-static](infra/web-static/nginx.conf) | `web-static:8080` |
| `/api/v1/health` (and `/api/*`) | HTTP `200` JSON health payload (`service`, `status`, `serverTime`) | `app:8080` |
| `/.well-known/security.txt` | HTTP `200` `text/plain; charset=utf-8` ([security.txt](infra/web-static/security.txt)) | `web-static:8080` |
| `/actuator` (e.g. `/actuator/health`) | Blocked at [HAProxy](infra/haproxy/haproxy.cfg) with HTTP `404` | Isolated on `app` internal management port `8081` |

Only HAProxy binds a host loopback port (`127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}:8080`). `postgres`, `app` (ports `8080` and internal management port `8081`), and `web-static` remain private on the `merkhet-internal` bridge network.

### Ephemeral mTLS (`cert-init`)

On every stack boot, `certs-anchor` (an inert, read-only, unprivileged `65534:65534` container with `network_mode: none` mounting `certs-postgres` and `certs-app` read-only) keeps the RAM-backed `tmpfs` mounts pinned so Docker Engine does not unmount and wipe them when `cert-init` exits (`restart: "no"`) before `postgres` or `app` start. Once `certs-anchor` is healthy, the one-shot `cert-init` service (`alpine/openssl`) executes [infra/certs/generate-certs.sh](infra/certs/generate-certs.sh):

- Mints a fresh 7-day ECDSA P-256 CA and separate PostgreSQL server (`CN=postgres`) and client (`CN=merkhet`) certificates inside a temporary directory.
- Writes isolated credential sets into two **RAM-backed `tmpfs` named volumes** (`4m` each) defined in [compose.yaml](compose.yaml):
  - `certs-postgres`: `ca.crt`, `server.crt`, and `server.key` (`0600`, owned by PostgreSQL UID/GID `70:70`) — no `client.pk8` or `ca.key`.
  - `certs-app`: `ca.crt`, `client.crt`, and unencrypted PKCS#8 DER `client.pk8` (`0400`, owned by non-root app UID/GID `10001:10001`) — no `server.key` or `ca.key`.
- Removes `ca.key` and the PEM `client.key` via an `EXIT` trap before `cert-init` exits.
- `postgres` enforces TLS 1.3 `cert` authentication (`hostssl ... cert`) via [infra/postgres/pg_hba.conf](infra/postgres/pg_hba.conf) and [infra/postgres/pg_ident.conf](infra/postgres/pg_ident.conf) with zero database passwords, and `app` connects using `pgjdbc` `sslmode=verify-full`.

### Stop the Stack (`compose down`)

Stop and remove containers and the Compose network while preserving `pgdata` (PostgreSQL data):

```bash
docker compose down
```

Stop the stack **and** wipe all named volumes (including `pgdata` and the `tmpfs`-backed `certs-postgres` and `certs-app` volumes) for a clean greenfield boot:

```bash
docker compose down -v
```

---

## Continuous Integration

GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) runs automatically on pushes to `main` and `initial`, pull requests targeting `main`, and manual `workflow_dispatch` triggers:

- **`build-and-verify`**: Sets up Temurin Java 25, Node 22, pnpm (from [frontend/package.json](frontend/package.json)), and Gradle (`gradle/actions/setup-gradle` with wrapper checksum validation), then runs `./gradlew projects`, `./gradlew check build`, and a second `./gradlew check` to confirm configuration-cache reuse.
- **`openspec-and-hygiene`**: Validates the OpenSpec schema and specs (`openspec schema validate`, `openspec validate --all --strict --no-interactive`), verifies `.gitignore` secret/workspace rules, enforces relative-path portability, and validates [compose.yaml](compose.yaml) with `docker compose config --quiet`.
- **`compose-smoke`**: Runs `docker compose up --build -d --wait`, verifies HTTP `200` responses on `/`, `/.well-known/security.txt`, and `/api/v1/health` plus HTTP `404` on `/actuator/health`, validates that every non-empty `app` log line is valid JSON with no `BEGIN PRIVATE KEY` marker, confirms plaintext PostgreSQL TCP connections (`sslmode=disable`) are rejected, tests restart coherence (`docker compose down` followed by `docker compose up -d --wait` and `/api/v1/health`), dumps diagnostics on failure, and always cleans up with `docker compose down -v --remove-orphans`.

---

## Repository Layout

The workspace follows a twelve-module acyclic Gradle layout rooted at `:app` with `:integration` dedicated to integration and end-to-end tests (see [ADR-0002](adr/0002-multi-module-gradle-dag-layout.md)):

| Module | Purpose |
| --- | --- |
| `build-logic` | Included Gradle build providing shared convention plugins (`merkhet.*`) |
| `:parent` | Java platform importing managed BOMs and constraining external versions from [gradle/libs.versions.toml](gradle/libs.versions.toml) |
| `:bom` | Java platform publishing version constraints for local Java modules |
| `:api` | OpenAPI 3.1 and AsyncAPI 3.0 contracts and API configuration |
| `:common` | Shared pure-Java utilities and common types |
| `:domain` | Pure-Java domain model and business rules |
| `:persistence` | Flyway migrations and database persistence layer |
| `:messaging` | RabbitMQ, SMTP, VAPID push, and STOMP adapters |
| `:app` | Spring Boot 4 application composition root (`org.larpconnect.merkhet.app`) |
| `:test` | Shared test fixtures and reusable ArchUnit rules (`archunit-junit6`) |
| `:integration` | Integration and Cucumber + Testcontainers acceptance suites |
| `:frontend` | SolidJS Player PWA workspace bridged into Gradle via `pnpm` |

---

## License

Licensed under the [Apache License 2.0](LICENSE).
