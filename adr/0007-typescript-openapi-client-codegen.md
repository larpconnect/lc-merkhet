# ADR-0007: Generate Frontend OpenAPI 3.1 Types with openapi-typescript and openapi-fetch

- Status: Proposed
- Date: 2026-12-10

## Context and Problem Statement

The `:frontend` SolidJS + Vite + TypeScript workspace consumes the same OpenAPI 3.1 file (`api/src/main/resources/openapi/openapi.yaml`) owned by `:api`. We need a TypeScript **Contract-First API** consumer that handles OpenAPI 3.1 schemas accurately, stays lightweight for offline-first Vite bundling, works ergonomically with SolidJS reactivity (`createResource`), and regenerates incrementally from Gradle.

## Considered Options

- `openapi-typescript` emitting a single gitignored `frontend/src/generated/api.d.ts` declaration file paired with the thin `openapi-fetch` runtime client (`baseUrl: ""`)
- `openapi-generator` `typescript-fetch` generating runtime TypeScript model and API client classes
- Hand-authored TypeScript interfaces synchronized manually with `openapi.yaml`

## Decision Outcome

Chosen option: "`openapi-typescript` emitting a single gitignored `frontend/src/generated/api.d.ts` declaration file paired with the thin `openapi-fetch` runtime client (`baseUrl: ""`)", because it supports OpenAPI 3.1 / JSON Schema Draft 2020-12 natively, adds minimal bundle weight on top of standard browser `fetch`, returns discriminated `{ data, error, response }` results matching SolidJS `createResource`, and avoids committing generated class trees.

### Consequences

- Good, because all schema types erase at build time while enforcing compile-time verification of request paths, parameters, and status-code response payloads (`200` and `503`).
- Good, because wiring `api/src/main/resources/openapi/openapi.yaml` as an input to the `:frontend` Gradle `pnpmGenerateApi` task automatically catches client breakage during `./gradlew check build`.
- Bad, because `openapi-typescript` provides compile-time typing without automatic runtime JSON schema validation in the browser (callers still handle unexpected network or malformed payloads defensively).
- Follow-up: Add `frontend/src/generated/` to `.gitignore`; confirm acceptance during review of `walking-skeleton-app`.
