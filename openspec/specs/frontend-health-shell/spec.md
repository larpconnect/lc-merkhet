# frontend-health-shell Specification

## Purpose

Provide the minimal SolidJS + Vite + TypeScript web shell in `:frontend` that fetches **LarpSync** backend health from same-origin `GET /api/v1/health` using generated OpenAPI TypeScript definitions and displays live status, server time, and error states.

## Requirements

### Requirement: Frontend calls GET /api/v1/health through the generated OpenAPI client
The `:frontend` application SHALL construct a same-origin `openapi-fetch` client typed strictly against the generated `paths` definition from `frontend/src/generated/api.d.ts` and fetch `/api/v1/health` when the root SolidJS view mounts and when the user activates refresh.

#### Scenario: Backend responds with healthy status payload
- **GIVEN** the same-origin `/api/v1/health` endpoint returns HTTP `200` with `{"service":"LarpSync","status":"ok","serverTime":"2026-12-10T12:00:00Z"}`
- **WHEN** the SolidJS root component renders and finishes loading
- **THEN** the page displays `LarpSync`, status `ok`, and the returned server timestamp

#### Scenario: Backend responds with degraded HTTP 503 payload
- **GIVEN** the same-origin `/api/v1/health` endpoint returns HTTP `503` with `{"service":"LarpSync","status":"degraded","serverTime":"2026-12-10T12:00:00Z"}`
- **WHEN** the SolidJS root component finishes loading
- **THEN** the page clearly indicates the `degraded` state and shows the returned server timestamp

#### Scenario: Network error occurs while querying backend health
- **GIVEN** fetching `/api/v1/health` fails with a network rejection or invalid response
- **WHEN** the SolidJS root component handles the failure
- **THEN** the page displays a user-visible unreachable error state
- **AND** allows retrying via the refresh action

### Requirement: Vite development server proxies API traffic to the local backend
The `:frontend` Vite configuration SHALL proxy `/api` requests to the target origin read from `MERKHET_API_ORIGIN`, defaulting to `http://localhost:8080`, so local frontend and backend development stay same-origin without broad CORS rules.

#### Scenario: Production bundle builds static assets without embedding a backend host
- **GIVEN** the SolidJS client uses a relative same-origin `baseUrl`
- **WHEN** `pnpm run build` completes
- **THEN** Vite emits static assets into `frontend/dist/` suitable for serving behind a reverse proxy
