# compose-ci-smoke-and-docs Specification

## Purpose

Automate end-to-end Docker Compose verification in GitHub Actions and keep `README.md` aligned with the live `docker compose up --build -d` and `docker compose down` workflow.

## Requirements

### Requirement: CI runs an end-to-end Docker Compose smoke verification job
The `.github/workflows/ci.yml` workflow SHALL define a read-only `compose-smoke` job that runs `docker compose up --build -d`, verifies public routes and `/actuator/health` denial, checks valid JSON `app` logs and plaintext PostgreSQL rejection, validates `down`/`up -d` restart coherence, and always runs `docker compose down -v`.

#### Scenario: Compose smoke job validates stack health and always cleans up
- **GIVEN** a pull request to `main` or push triggering `.github/workflows/ci.yml`
- **WHEN** the `compose-smoke` job executes on `ubuntu-latest`
- **THEN** it fails if any service fails healthchecks, if public routing or `/actuator/health` isolation breaks, if `app` emits malformed JSON logs, or if plaintext TCP access to PostgreSQL succeeds
- **AND** `docker compose down -v` executes even when an assertion step fails

### Requirement: README documents the live Docker Compose commands and ingress routes
The root `README.md` SHALL document `docker compose up --build`, `docker compose up --build -d`, `docker compose ps`, `docker compose logs -f`, `docker compose down`, `docker compose down -v`, optional port configuration via `.env.example`, the loopback URL `http://localhost:8080`, RAM-backed **Ephemeral mTLS** behavior, and the `compose-smoke` CI job, with the obsolete pre-Compose warning banner removed.

#### Scenario: Developer follows README instructions on a clean checkout
- **GIVEN** a workstation with Docker Compose v2 and a checkout containing `compose.yaml`
- **WHEN** a developer runs the `docker compose up --build -d` and `docker compose down` commands shown in `README.md`
- **THEN** the **LarpSync** page is reachable at `http://localhost:8080` showing live backend health from `/api/v1/health` without creating any manual passwords or `.env` secrets
