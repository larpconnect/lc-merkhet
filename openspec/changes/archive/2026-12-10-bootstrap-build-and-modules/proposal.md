## Why

The **Merkhet** repository currently contains only planning documents and has no build system, module skeleton, static-analysis gates, or secret-safe ignore rules. Establishing the Gradle multi-module foundation and automated architecture checks first gives the rest of the Milestone 1 **Walking Skeleton** (application contract/runtime, PostgreSQL + PostGIS smoke migration, and Docker Compose end-to-end setup) a reproducible, strictly verified baseline without retrofitting conventions onto feature code.

## What Changes

- Bootstrap the Gradle Kotlin DSL wrapper (`./gradlew`) targeting the Java 25 LTS toolchain while running cleanly on newer host JVMs (such as ambient OpenJDK 26.0.2), with Gradle daemon and configuration cache enabled by default.
- Introduce a single Gradle **Version Catalog** (`gradle/libs.versions.toml`) feeding both an included `build-logic` build and the `:parent` **Java Platform** module, plus a `:bom` **Java Platform** module declaring constraints across local publishable Java modules.
- Scaffold the 12-module repository skeleton (`build-logic`, `parent`, `bom`, `api`, `common`, `domain`, `persistence`, `messaging`, `app`, `test`, `integration`, and `frontend`) with one top-level package per Java module under `org.larpconnect.merkhet.<module>` (**Package-to-Module Parity**), empty placeholder **Module Configuration** classes for library modules, a stub **Module Composition Root** in `:app` (with no runnable web server or domain endpoints yet), and a minimal `:frontend` pnpm package bridged into `./gradlew check` and `./gradlew build`.
- Add shared **Convention Plugin** definitions in `build-logic` enforcing Spotless (Google Java Format, 100-character wrap), Checkstyle (500 SLOC class, 50 SLOC method, cyclomatic complexity 10, NPath complexity 200), Error Prone with JSpecify **Null-Marked** defaults via NullAway, SpotBugs, JaCoCo minimum coverage thresholds (85% line, 90% branch, excluding generated sources), JUnit 6+ execution, and ArchUnit verification covering acyclic module/package dependencies, **Package-to-Module Parity**, explicit Spring **Module Configuration** import strictly inside the **Module Composition Root**, and conservative guards for **Pure Factory Isolation** and **IOSP-Lite**.
- Expand `.gitignore` to ignore untracked secret material (`.env`, `.env.*` while retaining `!.env.example`, `*.pem`, `*.key`, `*.p12`, `*.jks`), frontend workspace artifacts (`node_modules/`, `dist/`), and common IDE metadata.
- Reconcile stale repository documentation so later changes read a single consistent architecture: remove legacy Guice, Apache Pekko, HornetQ, `:server`, and mocked-database integration mandates from `AGENTS.md` (aligning its version-registry wording with the **Version Catalog** and noting explicit Spring **Module Configuration**), update the outdated "6-module" count in `DESIGN.md`, and leave `openspec/config.yaml` typo cleanup optional or aligned.

### Out of Scope

- OpenAPI/AsyncAPI contract specifications, generated API stubs, Spring Boot web startup, Flyway/PostGIS migrations, and SolidJS UI code (deferred to the next change, `walking-skeleton-app`).
- Dockerfiles, HAProxy config, `compose.yaml`, ephemeral runtime-generated mTLS certificate provisioning, Testcontainers fixtures, Java Cucumber acceptance suites, and end-user runtime documentation in `README.md` (deferred to `compose-runtime-and-e2e`).
- Full 11-table multi-studio baseline schema, RabbitMQ, SeaweedFS, and Mailpit (deferred to follow-up Milestone 1 changes).

## Capabilities

### New Capabilities

- `gradle-build-foundation`: Reproducible Gradle Kotlin DSL wrapper pinned to Java 25 LTS toolchains, centralized **Version Catalog**, `:parent` and `:bom` **Java Platform** modules, full 12-module repository layout, and `:frontend` lifecycle task bridging through `pnpm`.
- `code-quality-and-architecture-gates`: Shared **Convention Plugin** enforcement across Java modules for formatting (Spotless), source metrics (Checkstyle), compile-time bug and **Null-Marked** checks (Error Prone + NullAway), bytecode analysis (SpotBugs), test coverage thresholds (JaCoCo 85% line / 90% branch with generated sources excluded), JUnit 6+ testing, and ArchUnit invariants (acyclic DAG, **Package-to-Module Parity**, explicit Spring **Module Composition Root**, and behavioral isolation guards).
- `repository-secret-hygiene`: Git ignore rules that prevent untracked local environment files, private keys, certificates, keystores, frontend build caches, and editor outputs from entering version control while keeping secret-free templates (`.env.example`) trackable.

### Modified Capabilities

<!-- None. No durable specs exist yet under openspec/specs/. -->

## Impact

- **Repository files added:** `gradlew`, `gradlew.bat`, `gradle/wrapper/*`, `gradle.properties`, `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `build-logic/`, `config/checkstyle/`, `config/spotbugs/`, and skeleton directories for `parent/`, `bom/`, `api/`, `common/`, `domain/`, `persistence/`, `messaging/`, `app/`, `test/`, `integration/`, and `frontend/`.
- **Repository files modified during apply:** `.gitignore`, `AGENTS.md`, and `DESIGN.md` (doc alignment only; no runtime APIs or external systems are affected yet).
- **Tooling assumptions:** Requires local JDK 25 installed for Gradle Java toolchain resolution (alongside any Gradle-9.4+-compatible daemon JVM), network access during initial dependency download, and `pnpm` available on `PATH` for the `:frontend` lifecycle bridge.
- **Downstream changes unlocked:** `walking-skeleton-app` and `compose-runtime-and-e2e` build directly inside these modules, inheriting all verification gates from day one.
