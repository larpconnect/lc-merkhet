## MODIFIED Requirements

### Requirement: Frontend workspace participates in root Gradle verification
The `:frontend` module SHALL declare a `package.json` manifest pinned with a `packageManager` field, install dependencies via `pnpm install --frozen-lockfile`, generate TypeScript OpenAPI types via `generate:api` using `api/src/main/resources/openapi/openapi.yaml` as an input, and bridge its `lint`, `typecheck`, `test`, and `build` scripts through configuration-cache-safe `pnpm` tasks wired into Gradle's `check` and `build` lifecycle.

#### Scenario: Aggregate verification includes frontend workspace checks
- **GIVEN** a workstation or clean CI runner with `pnpm` available on `PATH` and workspace scripts defined in `frontend/package.json`
- **WHEN** a contributor runs the root Gradle check and build tasks
- **THEN** the `:frontend` lint, typecheck, test, and build tasks run as dependencies of the root lifecycle
- **AND** a non-zero exit status from any `pnpm` script fails the Gradle build

#### Scenario: Aggregate verification runs frozen-lockfile install and OpenAPI codegen first
- **GIVEN** a clean checkout containing `frontend/pnpm-lock.yaml` and `api/src/main/resources/openapi/openapi.yaml`
- **WHEN** a contributor runs the root Gradle check and build tasks
- **THEN** `:frontend` executes `pnpm install --frozen-lockfile` and `generate:api` prior to `lint`, `typecheck`, `test`, and `build`
