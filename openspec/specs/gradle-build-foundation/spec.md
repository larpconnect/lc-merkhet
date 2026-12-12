# gradle-build-foundation Specification

## Purpose

Provide a reproducible Gradle Kotlin DSL multi-module build foundation for **Merkhet** pinned to the Java 25 LTS toolchain, with centralized external and local dependency constraints via the **Version Catalog** and **Java Platform** modules (`:parent`, `:bom`) and root verification bridging into the `:frontend` `pnpm` workspace.

## Requirements

### Requirement: Wrapper builds target the pinned Java 25 LTS toolchain
The build system SHALL include a committed Gradle Kotlin DSL wrapper running Gradle 9.4 or newer so builds execute on supported host JVMs while compiling and testing Java modules exclusively against a Java 25 LTS toolchain, with the Gradle daemon and configuration cache enabled by default.

#### Scenario: Host JVM is newer than the target Java 25 toolchain
- **GIVEN** a workstation whose default Java runtime is OpenJDK 26 with OpenJDK 25 installed for toolchain discovery
- **WHEN** a contributor invokes the Gradle wrapper to run verification and build tasks
- **THEN** the wrapper completes without requiring manual default-JVM switching
- **AND** Java compilation targets Java 25 bytecode

#### Scenario: Default build configuration activates daemon and configuration cache
- **GIVEN** the committed root Gradle properties configuration
- **WHEN** a contributor runs verification without supplying command-line daemon or cache flags
- **THEN** Gradle runs with the daemon enabled
- **AND** Gradle runs with the configuration cache enabled

### Requirement: Third-party and local dependency constraints are centralized
The build system SHALL declare all external library and plugin versions strictly inside the repository **Version Catalog** (`gradle/libs.versions.toml`), reuse that catalog from `build-logic` and the `:parent` **Java Platform** module, and publish constraints for local Java modules (`:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, and `:test`) through the `:bom` **Java Platform** module.

#### Scenario: Subproject references a managed external dependency
- **GIVEN** a Java subproject build script in the **Merkhet** workspace
- **WHEN** it declares a dependency or plugin version managed centrally
- **THEN** the build script resolves the version from the **Version Catalog** or `:parent` platform rather than embedding a literal version string

#### Scenario: Local platform publishes every local Java module constraint
- **GIVEN** the `:bom` **Java Platform** configuration
- **WHEN** Gradle inspects its declared dependency constraints
- **THEN** `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, and `:test` are all constrained by `:bom`

### Requirement: Multi-module layout exposes the agreed repository topology
The workspace SHALL register the included `build-logic` build together with subprojects `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, and `:frontend` in an acyclic module dependency graph rooted at `:app` for runtime composition and `:integration` for end-to-end tests.

#### Scenario: Bootstrapped repository enumerates and builds all subprojects
- **GIVEN** a clean checkout of the bootstrapped **Merkhet** skeleton prior to domain feature work
- **WHEN** a contributor queries the Gradle project list and runs the aggregate check and build lifecycle
- **THEN** all eleven subprojects under the root build are registered alongside the included `build-logic` build
- **AND** the aggregate build completes without errors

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
