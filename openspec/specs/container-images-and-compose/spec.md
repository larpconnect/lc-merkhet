# container-images-and-compose Specification

## Purpose

Package **Merkhet** (`:app`) and the compiled **LarpSync** frontend (`web-static`) as hardened read-only non-root multi-stage Docker images fronted by HAProxy and orchestrated via a secret-free root `compose.yaml` launchable with `docker compose up --build -d`.

## Requirements

### Requirement: Docker build context excludes secrets and workspace build artifacts
The repository root `.dockerignore` SHALL exclude `.git/`, `.gradle/`, `**/build/`, `frontend/node_modules/`, `frontend/dist/`, `frontend/src/generated/`, `.env`, `.env.*`, `*.pem`, `*.key`, `*.p12`, `*.jks`, `.agents/`, `.idea/`, and `.vscode/` from Docker image build contexts while retaining `.env.example` only if ignored explicitly or unneeded at build time.

#### Scenario: Local secret files are omitted from image builds
- **GIVEN** an untracked `.env` or `*.key` file in the repository working tree
- **WHEN** Docker builds `docker/app.Dockerfile` or `docker/web-static.Dockerfile`
- **THEN** the secret file is excluded by `.dockerignore` and never enters the build context

### Requirement: Multi-stage Dockerfiles produce hardened non-root runtime images
The repository SHALL provide `docker/app.Dockerfile` (compiling `:app:bootJar` on Temurin 25 JDK and running on a non-root UID/GID `10001:10001` Java 25 JRE runtime) and `docker/web-static.Dockerfile` (building `frontend/dist/` via Node 22 and `pnpm@12.9.1` with OpenAPI type generation and serving it on non-root `nginx/nginx-unprivileged:1.30-alpine` alongside RFC 9116 `/.well-known/security.txt`, SPA fallback routing, and `/healthz`).

#### Scenario: Static web tier serves SPA assets, security.txt, and healthz without root privileges
- **GIVEN** the `web-static` container is running with a read-only root filesystem and writable tmpfs mounts for `/tmp`, `/var/cache/nginx`, and `/var/run`
- **WHEN** requests hit `/`, `/t/demo-studio`, `/.well-known/security.txt`, and `/healthz` inside the Compose network
- **THEN** `/` and `/t/demo-studio` return HTTP `200` `index.html`, `/.well-known/security.txt` returns HTTP `200` `text/plain` RFC 9116 content, and `/healthz` returns HTTP `200`

### Requirement: HAProxy front door routes public paths and blocks Actuator endpoints
The `infra/haproxy/haproxy.cfg` **Front Door Proxy** SHALL forward `/api` and `/api/*` to `app` (checked against **Internal Management Port** `8081` `/actuator/health/readiness`), forward `/.well-known/security.txt` and remaining paths to `web-static` (checked against `/healthz`), deny `/actuator` and `/actuator/*` with HTTP `404`, and attach baseline security headers (`X-Content-Type-Options`, `Referrer-Policy`, `X-Frame-Options`).

#### Scenario: Public browser ingress resolves frontend, health API, and security.txt while hiding Actuator
- **GIVEN** the full Docker Compose stack is healthy
- **WHEN** a client sends HTTP requests to `http://127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}` for `/`, `/api/v1/health`, `/.well-known/security.txt`, and `/actuator/health`
- **THEN** `/` serves the **LarpSync** HTML shell (`200`), `/api/v1/health` returns JSON `{"service":"LarpSync","status":"ok",...}` (`200`), `/.well-known/security.txt` returns `200`, and `/actuator/health` returns `404`

### Requirement: Root Compose manifest orchestrates the stack with PostgreSQL 18 persistence and loopback ingress
The root `compose.yaml` SHALL define `cert-init`, `postgres` (`postgis/postgis:18-3.6-alpine` mounting persistent volume `pgdata` at `/var/lib/postgresql`), `app` (read-only rootfs), `web-static` (read-only rootfs), and `haproxy` (read-only rootfs) on an internal network, publish only `haproxy` on `127.0.0.1:${MERKHET_PUBLIC_PORT:-8080}:8080`, back `certs-postgres` and `certs-app` with `tmpfs` volumes, declare service healthchecks and startup ordering, and pair with a secret-free `.env.example`.

#### Scenario: Compose boots cleanly from empty volumes and survives down/up restart
- **GIVEN** a Docker host with no running **Merkhet** containers or volumes
- **WHEN** an operator runs `docker compose up --build -d`, stops with `docker compose down`, and restarts with `docker compose up -d`
- **THEN** all long-running services (`postgres`, `app`, `web-static`, `haproxy`) reach the `healthy` state on both initial boot and restart
- **AND** `docker compose down -v` removes containers, the internal network, and named volumes cleanly
