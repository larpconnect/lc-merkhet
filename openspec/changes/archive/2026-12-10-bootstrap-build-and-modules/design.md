## Context

**Merkhet** (`org.larpconnect.merkhet`, repository `lc-merkhet`, published externally as **LarpSync**) is currently greenfield: the repository contains only design and governance documentation (`DESIGN.md`, `AGENTS.md`, `README.md`, `glossary/`, `.gitignore`, and OpenSpec configuration). An inspection of the repository root confirms that no `adr/` directory exists yet, so there are zero prior in-force ADRs constraining this design.

Observed local WSL development environment constraints:

- Both OpenJDK 25 (`java-25-openjdk-amd64`) and OpenJDK 26 (`26.0.2`) are installed, with OpenJDK `26.0.2` active by default on `PATH`.
- No global `gradle` binary is installed on `PATH`, so the wrapper bootstrap task must generate `./gradlew` and `gradle/wrapper/*` without assuming a preinstalled system Gradle (for example via an official Gradle 9.x Docker image or temporary distribution archive, deleted afterward).
- `docker compose` `2.40.3`, Node `v22.22.1`, and `pnpm` `12.9.1` are available locally.
- `.gitignore` currently covers only Gradle and Eclipse entries, omitting local environment files, cryptographic key material, frontend outputs, and common IDE files.
- `AGENTS.md` contains legacy mandates carried over from a different architecture (Guice per-package modules, Apache Pekko on Scala 3, HornetQ, `:server`, mocked-database integration tests, and standalone `build-logic` version registry text) that conflict with the authoritative Spring Boot 4.x target in `DESIGN.md` and the module list in `openspec/config.yaml`.

This change is step 1 of the three-change Milestone 1 **Walking Skeleton** sequence (`bootstrap-build-and-modules` -> `walking-skeleton-app` -> `compose-runtime-and-e2e`). See `proposal.md` for motivation and scope, and `specs/*/spec.md` for normative verification requirements.

## Goals / Non-Goals

**Goals:**

- Establish a reproducible Gradle Kotlin DSL build (`./gradlew`) compatible with Java 25 and Java 26 daemon JVMs while compiling and testing exclusively against the Java 25 LTS toolchain.
- Enable the Gradle daemon and configuration cache by default in `gradle.properties`, keeping every custom task configuration-cache compatible.
- Centralize all external library and plugin versions inside a single **Version Catalog** (`gradle/libs.versions.toml`) consumed by `build-logic` and `:parent`, with `:bom` constraining all local publishable Java modules.
- Scaffold all 12 repository modules (`build-logic`, `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, `:frontend`) with strict **Package-to-Module Parity** and acyclic dependencies.
- Wire reusable `build-logic` **Convention Plugin** modules enforcing Spotless, Checkstyle, Error Prone + NullAway (**Null-Marked** via JSpecify), SpotBugs, JUnit 6+, JaCoCo (85% line / 90% branch, excluding generated code), and `archunit-junit6`.
- Integrate `:frontend` placeholder `lint`, `typecheck`, `test`, and `build` scripts via `pnpm` into `./gradlew check build`.
- Protect the working tree against accidental credential or artifact commits via `.gitignore`, and align legacy prose in `AGENTS.md` and `DESIGN.md`.

**Non-Goals:**

- Defining OpenAPI/AsyncAPI contracts, running code generators, starting a Spring Boot HTTP server, adding Flyway/PostGIS migrations, or installing SolidJS/Vite dependencies (`walking-skeleton-app`).
- Creating Dockerfiles, HAProxy routing, `compose.yaml`, ephemeral runtime-generated mTLS provisioning, Testcontainers fixtures, Java Cucumber `.feature` suites, or full runtime docs in `README.md` (`compose-runtime-and-e2e`).
- Creating the 11-table multi-studio database schema or configuring RabbitMQ, SeaweedFS, and Mailpit (follow-up Milestone 1 changes).
- Adopting `spec-as-source` fenced-Gherkin extraction or modifying `openspec/config.yaml` schema/workflow definitions during this change.

## Architecture Overview (Strict C4)

Diagrams below use plain Mermaid `flowchart` syntax under strict C4 level separation: deployable/executable runtime units appear strictly at Level 2 (Container), and Gradle Java modules appear strictly at Level 3 (Component) rather than being modeled as containers. Level 4 (Code) and Deployment diagrams are intentionally omitted because no domain classes or runtime infrastructure exist in this change; Deployment will be introduced in `compose-runtime-and-e2e`.

### Level 1: System Context

```mermaid
flowchart LR
  contributor["Contributor [Person]: Builds, formats, and verifies the repository locally"]
  ci["CI Runner [External System]: Executes automated verification on commits"]
  workspace["Merkhet Build Workspace [Software System]: Gradle Kotlin DSL and pnpm multi-module repository"]
  registries["Artifact Registries [External System]: Maven Central, Gradle Plugin Portal, and npm registry"]
  toolchains["Local Toolchains [External System]: Installed JDK 25 LTS runtime and pnpm CLI"]

  contributor -->|"Runs ./gradlew check build"| workspace
  ci -->|"Runs ./gradlew check build"| workspace
  workspace -->|"Resolves libraries and plugins via HTTPS"| registries
  workspace -->|"Invokes javac, java, and pnpm locally"| toolchains
```

- **Boundary:** `Merkhet Build Workspace` owns build logic, module layout, architecture rules, and ignore configuration; external registries and installed runtimes stay outside the repository boundary.
- **Actors:** Both local contributors and CI runners share the single `./gradlew check build` entry point with no divergent shell scripts.
- **Relationships:** External registries are contacted only when populating or refreshing Gradle caches (no runtime external APIs exist yet).
- **Assumptions:** Contributors have JDK 25 installed for Gradle toolchain detection and `pnpm` available on `PATH`.
- **Open questions:** Whether CI will enable Gradle toolchain auto-provisioning (e.g., Foojay resolver plugin) in addition to preinstalled JDK 25 images.

### Level 2: Container (Stubbed Buildable Targets)

```mermaid
flowchart TB
  contributor["Contributor [Person]"]

  subgraph merkhet["Merkhet Build Workspace [Software System]"]
    server["Merkhet Server Application [Container: Java 25 JVM executable JAR, stubbed]"]
    pwa["Player PWA Static Bundle [Container: Static HTML/JS/CSS bundle via Vite, stubbed]"]
    integration["Integration Verification Suite [Container: Java 25 JUnit 6 + Cucumber test runner, stubbed]"]
  end

  contributor -->|"Builds and unit-tests via :app:build"| server
  contributor -->|"Checks and builds via :frontend:build"| pwa
  contributor -->|"Verifies via :integration:test"| integration
  integration -.->|"Planned in compose-runtime-and-e2e: exercises black-box stack"| server
  integration -.->|"Planned in compose-runtime-and-e2e: exercises static routes"| pwa
```

- **Boundary:** Three distinct executable/deployable targets are modeled as containers inside the workspace, all initialized as minimal compile-and-check stubs in this change.
- **Responsibilities:** The server container hosts the future Spring Boot 4.x backend, the PWA bundle hosts the future static frontend served by `web-static`, and the integration suite is a standalone test execution unit rather than shipped production code.
- **No runtime links yet:** Dashed edges denote planned Milestone 1 interactions in `compose-runtime-and-e2e`; no HTTP, database, or network sockets exist after applying this change.
- **Excluded from C4 runtime containers:** Build-time Gradle platforms (`build-logic`, `:parent`, `:bom`) and the compile-time test utility library (`:test`) are not runnable containers and are cataloged in the Gradle Build-Scope Table below.
- **Assumptions:** `:app` remains the sole server deployable container in v1.0 (no separate worker container is split out at bootstrap).

### Level 3: Component (Java Modules Inside Merkhet Server Application)

```mermaid
flowchart TB
  subgraph server["Merkhet Server Application [Container: Java 25 JVM executable JAR, stubbed]"]
    app[":app [Component: Gradle module, Module Composition Root]"]
    api[":api [Component: Gradle module, OpenAPI/AsyncAPI contracts and DTOs]"]
    messaging[":messaging [Component: Gradle module, broker and outbound dispatch adapters]"]
    persistence[":persistence [Component: Gradle module, Flyway migrations and repositories]"]
    domain[":domain [Component: Gradle module, pure Java domain model and rules]"]
    common[":common [Component: Gradle module, shared pure Java utilities and nullability helpers]"]
  end

  app -->|"Imports ApiConfiguration"| api
  app -->|"Imports MessagingConfiguration"| messaging
  app -->|"Imports PersistenceConfiguration"| persistence
  app -->|"Imports DomainConfiguration"| domain
  app -->|"Imports CommonConfiguration"| common

  messaging -->|"Uses contract models"| api
  messaging -->|"Uses domain types"| domain
  messaging -->|"Uses shared utilities"| common

  persistence -->|"Uses domain types"| domain
  persistence -->|"Uses shared utilities"| common

  api -->|"Uses shared utilities"| common
  domain -->|"Uses shared utilities"| common
```

- **Boundary:** Every box is a Gradle Java module compiled into the server application, owning strictly one top-level package `org.larpconnect.merkhet.<module>` (**Package-to-Module Parity**).
- **Directionality:** Dependencies form a strict DAG converging downward on `:domain` and `:common`; `:domain` and `:api` stay independent of `:persistence`, `:messaging`, and `:app`.
- **Spring composition:** Each library module (`:api`, `:common`, `:domain`, `:persistence`, `:messaging`) declares one public **Module Configuration** class (`@Configuration(proxyBeanMethods = false)` where stateless) containing no cross-module `@Import` or broad `@ComponentScan`. Only `:app` acts as the **Module Composition Root** and imports those classes via `@Import`.
- **Assumptions:** `:messaging` may reference `:api` for future AsyncAPI envelope payloads; if it remains purely domain-driven in Milestone 3, that compile edge can be removed without breaking downstream modules.
- **Open questions:** None blocking bootstrap; `:integration` and `:test` compile edges sit outside the shipped JAR and are listed directly below.

### Non-Container Build-Scope & Test-Scope Modules

| Module | Gradle Role | Top-Level Package | Dependency Edges |
| --- | --- | --- | --- |
| `build-logic` | Included composite build (`includeBuild`) providing each **Convention Plugin** | `org.larpconnect.merkhet.buildlogic` (or precompiled script plugins `merkhet.*`) | Reads `../gradle/libs.versions.toml` via `dependencyResolutionManagement` |
| `:parent` | `java-platform` (`allowDependencies()`) | None (no sources) | Imports managed BOMs (Spring Boot 4.x BOM, JUnit 6.x BOM) and constrains third-party versions from `gradle/libs.versions.toml` |
| `:bom` | `java-platform` | None (no sources) | Publishes `api` constraints on `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, and `:test` |
| `:test` | `java-library` (shared test fixtures and reusable ArchUnit rules) | `org.larpconnect.merkhet.test` | Main classpath depends on `:common` (plus JUnit 6 / AssertJ / ArchUnit APIs); never imported by production `implementation` scopes |
| `:integration` | `java-library` (integration/E2E test suite only; empty `src/main` or no main classes) | `org.larpconnect.merkhet.integration` | `testImplementation` on `:app`, `:api`, `:persistence`, `:messaging`, `:domain`, `:common`, and `:test` |
| `:frontend` | Gradle wrapper project bridging `pnpm` lifecycle scripts | None (TypeScript workspace in `frontend/`) | No Java module dependency in this change (TypeScript codegen wiring from `:api` lands in `walking-skeleton-app`) |

## Decisions

1. **Gradle 9.4+ wrapper pinning the Java 25 LTS toolchain:**
   - *Choice:* Generate the Gradle Kotlin DSL wrapper on the latest stable Gradle `9.x` release (`>= 9.4.0`), configure `java.toolchain.languageVersion = JavaLanguageVersion.of(25)` in `build-logic`, and set `org.gradle.daemon=true` and `org.gradle.configuration-cache=true` in `gradle.properties`.
   - *Rationale:* Gradle 9.1 added Java 25 support and Gradle 9.4 added Java 26 daemon support; because WSL currently defaults to OpenJDK `26.0.2` alongside installed OpenJDK `25`, pinning `9.4+` avoids failures when running `./gradlew` without manual `JAVA_HOME` toggling while ensuring reproducible Java 25 LTS bytecode.
   - *Alternatives considered:* Requiring developers to manually switch system `java` to 25 (fragile across shells and IDEs); targeting Java 26 directly (violates the Java 25 LTS requirement).

2. **Twelve-module acyclic DAG with Package-to-Module Parity:**
   - *Choice:* Include `build-logic` plus subprojects `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, and `:frontend`, each Java module strictly owning `org.larpconnect.merkhet.<module>`.
   - *Rationale:* Matches `openspec/config.yaml` and preserves `:integration` from `AGENTS.md` so fast unit tests remain cleanly separated from future Cucumber + Testcontainers runs. Empty library module stubs establish boundaries before code accumulates.
   - *Alternatives considered:* Deferring `:domain` and `:messaging` until Milestone 2/3 (smaller initial tree, but forces later churn to `settings.gradle.kts`, `:bom`, `:app`, and ArchUnit rules).

3. **Single Version Catalog feeding `build-logic`, `:parent`, and local `:bom`:**
   - *Choice:* Keep every external plugin and library version exclusively in `gradle/libs.versions.toml`. Wire `build-logic/settings.gradle.kts` to import that same file (`from(files("../gradle/libs.versions.toml"))`). Have `:parent` expose platform BOM imports and constraints derived from the catalog for Java modules; have `:bom` expose constraints for the seven local Java modules (`:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`).
   - *Rationale:* Reconciles `DESIGN.md` (`libs.versions.toml`), `AGENTS.md` (centralized registry in `build-logic`), and `openspec/config.yaml` (`:parent` and `:bom`) without duplicating version numbers.
   - *Alternatives considered:* Hardcoding Kotlin constants inside `build-logic` (breaks Renovate/Dependabot standard catalog awareness and duplicates `libs.versions.toml`).

4. **Spring Boot 4.x stack with explicit per-module Module Configuration:**
   - *Choice:* Standardize on Spring Boot 4.x (latest stable `4.x`, `>= 4.1.0`, aligning with Spring Framework 7, Jackson 3 under `tools.jackson`, and `DESIGN.md`'s Spring Security 7.0.5+ baseline) and require each library module to expose exactly one public `@Configuration` class (`ApiConfiguration`, `CommonConfiguration`, `DomainConfiguration`, `PersistenceConfiguration`, `MessagingConfiguration`), with no `@Import` of sibling module configurations outside test scopes and no broad classpath scanning. Only `:app`'s `MerkhetApplicationConfiguration` (or future `MerkhetApplication`) imports them. In this bootstrap change, `:app` uses only `spring-context` annotations (no embedded servlet server started yet).
   - *Rationale:* Retains the explicit composition-at-the-root discipline of the retired Guice convention while remaining idiomatic to Spring without a second DI container.
   - *Alternatives considered:* Broad `@SpringBootApplication(scanBasePackages = "org.larpconnect.merkhet")` scanning (easier boilerplate, weaker explicit wiring guarantees); one `@Configuration` class per package layer (excessive boilerplate in nested packages); keeping Guice alongside Spring (legacy artifact, unnecessary dual-container complexity).

5. **Convention Plugin decomposition in `build-logic`:**
   - *Choice:* Define composable precompiled Kotlin DSL plugins under `build-logic/src/main/kotlin/`:
     - `merkhet.platform` — applies `java-platform` to `:parent` and `:bom`.
     - `merkhet.java-conventions` — applies Java 25 toolchain, `:parent` platform enforcement, JUnit `6.1+` Platform (`useJUnitPlatform()`), JSpecify, Spotless (`googleJavaFormat` with 100-char line limit, excluding `build/generated/**`), Checkstyle (`config/checkstyle/checkstyle.xml` with `FileLength` max 500 excluding blanks/comments or configured source limit, `MethodLength` max 50 ignoring empties/comments, `CyclomaticComplexity` max 10, `NPathComplexity` max 200, `LineLength` max 100, `maxWarnings = 0`, excluding `build/generated/**`), Error Prone (`net.ltgt.errorprone`) + NullAway (`net.ltgt.nullaway`), SpotBugs (`com.github.spotbugs`, effort max / report level medium, `config/spotbugs/exclude.xml` excluding generated classes), and JaCoCo (minimum `0.85` `LINE` and `0.90` `BRANCH` covered ratios on handwritten main classes, using `limit` rules guarded or filtered so generated packages under `build/generated` and empty stub configuration classes do not produce spurious failures when zero executable instructions/branches exist).
     - `merkhet.java-library` — combines `java-library` and `merkhet.java-conventions`.
     - `merkhet.spring-app` — combines `java` (ready for `org.springframework.boot` in `walking-skeleton-app`) and `merkhet.java-conventions`.
     - `merkhet.integration-test` — combines `java` and `merkhet.java-conventions` with JaCoCo main-source coverage verification disabled (because `:integration` carries test suites only, not production bytecode).
   - *Version baselines (exact latest compatible stable patches verified during apply against Maven Central / Gradle Plugin Portal):* Gradle `9.4+` (latest `9.x`), Spring Boot BOM `4.1+` (latest `4.x`), JUnit BOM `6.1+`, ArchUnit `1.5+` using **`com.tngtech.archunit:archunit-junit6`** (ArchUnit 1.5 introduced dedicated JUnit 6 artifacts because `archunit-junit5` targets JUnit Platform 1.x), Error Prone `2.x` (`net.ltgt.errorprone`), NullAway `0.14+` (`net.ltgt.nullaway`), SpotBugs `4.10+` (`com.github.spotbugs`), Checkstyle `14.x` (or latest compatible with Gradle 9's Checkstyle worker), Spotless `8.x` + latest `google-java-format` supporting Java 25 syntax, JaCoCo `0.8.16+`, JSpecify `1.0.0`, plus ecosystem dependency entries for `mug`, `guava`, `caffeine`, `slf4j`/`logback`, `assertj`, `mockito`, and `commons-lang3` as constrained references in `libs.versions.toml` / `:parent`.
   - *Rationale:* Centralizing plugins removes copy-paste drift across nine Java projects and guarantees `walking-skeleton-app` and `compose-runtime-and-e2e` inherit every gate automatically.
   - *Alternatives considered:* Root `subprojects {}` script injection (discouraged in Gradle 9 and incompatible with future Isolated Projects / clean configuration caching).

6. **JSpecify `@NullMarked` paired with NullAway for default non-nullability:**
   - *Choice:* Annotate every handwritten package's `package-info.java` with `@org.jspecify.annotations.NullMarked`, mark nullable values exclusively with `@org.jspecify.annotations.Nullable`, and enforce via NullAway configured in JSpecify mode under Error Prone (`annotatedPackages = ["org.larpconnect.merkhet"]`, severity `ERROR`).
   - *Rationale:* Spring Framework 7 / Spring Boot 4 standardized on JSpecify annotations, eliminating annotation mismatch across Spring boundaries and enforcing `AGENTS.md` non-null-by-default semantics at compile time with negligible overhead.
   - *Alternatives considered:* SpotBugs/JSR-305 `@ParametersAreNonnullByDefault` (deprecated/split-package issues on modern Java and superseded by JSpecify in Spring 7); runtime `Objects.requireNonNull` checks (contradicts `AGENTS.md` guidance not to test non-null parameters for nullability).

7. **ArchUnit (`archunit-junit6`) scope and behavioral isolation enforcement:**
   - *Choice:* Host reusable `ArchRule` definitions in `:test` (`org.larpconnect.merkhet.test.ArchitectureRules`) and invoke them via a lightweight `@AnalyzeClasses` test class in each Java module (plus an aggregate cross-module check in `:app` inspecting `org.larpconnect.merkhet..`). Rules enforce:
     1. Zero cyclic package slices (`slices().matching("org.larpconnect.merkhet.(*)..").should().beFreeOfCycles()` and subpackage slice freedom).
     2. **Package-to-Module Parity**: every production class compiled by module `<m>` resides inside `org.larpconnect.merkhet.<m>` (including subpackages).
     3. `@NullMarked` annotation present on every handwritten production package (`package-info.java`).
     4. Library **Module Configuration** count `<= 1` public `@Configuration` class per library module, and no `@Import` targeting another module's `@Configuration` class in production sources (exemption granted strictly to `:app`).
     5. Prohibition on `@ComponentScan` and unnarrowed `@SpringBootApplication` scanning outside explicit `scanBasePackageClasses` scoped to the declaring module (none in library modules).
     6. Conservative **Pure Factory Isolation**: production methods (excluding constructors, synthetic/lambda bridge methods, Java `record` types, builders, generated classes, and exception-creation statements `throw new ...`; `@Bean` factory methods remain subject to pure constructor invocation unless delegating) that invoke a constructor of a non-JDK-collection, non-exception type must not also invoke unrelated non-constructor methods on collaborators inside the same bytecode body.
     7. **IOSP-Lite** transparency: pure bytecode inspection cannot reliably distinguish every trivial JDK helper call from meaningful domain branching without high false-positive rates; therefore, Checkstyle complexity limits plus ArchUnit layer/cycle and **Pure Factory Isolation** guards enforce the mechanical parts automatically, while full semantic **IOSP-Lite** separation is enforced through unit-test design and code review (with option to tighten via a targeted ArchUnit predicate once domain services land in Milestone 2).
   - *Rationale:* Keeps automated gates deterministic, honest, and green without forcing contrived contortions or suppressed warnings on empty stubs or valid Java 25 idioms.
   - *Alternatives considered:* Aggressive custom bytecode heuristic for full **IOSP-Lite** on day one (high maintenance burden and brittle false positives against zero real services to calibrate it against); skipping factory isolation automation completely (leaves a core `AGENTS.md` constraint unguarded).

8. **Frontend Gradle bridge using `pnpm` from `PATH`:**
   - *Choice:* Create `frontend/package.json` (private package `merkhet-frontend`, `"packageManager": "pnpm@12.9.1"`, placeholder `lint`, `typecheck`, `test`, and `build` scripts printing concise no-op confirmation messages) and `frontend/build.gradle.kts` registering configuration-cache-safe `Exec` tasks (`pnpmLint`, `pnpmTypecheck`, `pnpmTest`, `pnpmBuild`) invoking `pnpm run <script>` with `workingDir = projectDir`, wired into Gradle lifecycle tasks `check` and `build`.
   - *Rationale:* Node `22.22.1` and `pnpm` `12.9.1` are already installed in WSL, matching `pnpm` directly avoids Gradle 9 plugin compatibility lag from downloaded-Node plugins and keeps builds fast and offline-friendly once cached.
   - *Alternatives considered:* `com.github.node-gradle.node` or `org.siouan.frontend-jdk21` (adds download overhead and risks Gradle 9 configuration-cache incompatibilities for a stub phase; easy to revisit later if contributors hit Node drift).

9. **Secret-safe `.gitignore` baseline and legacy doc alignment:**
   - *Choice:* Append `.gitignore` patterns ignoring `.env`, `.env.*`, `!.env.example`, `*.pem`, `*.key`, `*.p12`, `*.jks`, `node_modules/`, `dist/`, `.idea/`, `*.iml`, and local `.vscode/*` while keeping `!.vscode/settings.json` trackable. Update `AGENTS.md` during apply to replace the legacy Guice, Apache Pekko (Scala 3), HornetQ, `:server`, and mocked-database integration lines with the agreed Spring Boot 4.x, explicit **Module Configuration**, RabbitMQ 4.3+, `:app`, `:integration` (Java Cucumber + Testcontainers), and **Version Catalog** wording; update the "6-module" count in `DESIGN.md` to match the 12-module layout.
   - *Rationale:* Satisfies the zero-committed-secrets invariant from commit one and prevents later implementation sessions or parallel workers from acting on contradictory legacy rules in `AGENTS.md`.
   - *Note:* Per strict verification hygiene, if `.vscode/settings.json` stays disabling Java null analysis for IDE convenience, NullAway remains the authoritative compiler gate in Gradle.

10. **Planned durable ADRs (authored in the `adr` step):**
    - `adr/0001-explicit-spring-module-configuration.md`
    - `adr/0002-multi-module-gradle-dag-layout.md`
    - `adr/0003-centralize-versions-in-catalog-and-platforms.md`
    - `adr/0004-jspecify-and-nullaway-default-nullability.md`
    - `adr/0005-archunit-junit6-and-isolation-enforcement.md`

## Risks / Trade-offs

- **[Plugin/tool version mismatch with Gradle 9.4+ or Java 25 bytecode] ->** Some combinations of Checkstyle, SpotBugs, Spotless (`google-java-format`), Error Prone, and NullAway can lag slightly behind the newest Gradle 9 patch or reject Java 25 classfile version 69 with default flags. *Mitigation:* Pin exact tested latest stable versions in `gradle/libs.versions.toml` while verifying `./gradlew check build` incrementally on the very first module (`:common`) before wiring remaining modules, and keep configuration-cache compatibility verified on a second warm `./gradlew check` invocation.
- **[Gradle wrapper bootstrapping without system `gradle`] ->** Running `gradle wrapper` natively in WSL will fail because `gradle` is absent from `PATH`. *Mitigation:* Generate the wrapper files once during apply using an official `gradle:9-jdk25` (or exact pinned `9.x`) container image or temporary official distribution zip verified by SHA-256 checksum, then commit `gradlew`, `gradlew.bat`, and `gradle/wrapper/*` so no contributor needs Gradle preinstalled.
- **[JaCoCo coverage failures on empty stub modules] ->** Empty `@Configuration` classes contain only a default synthetic no-arg constructor; if JaCoCo counts that constructor as uncovered lines, stub modules will fail the 85% line check. *Mitigation:* Configure JaCoCo coverage exclusions for generated sources and cover each module's placeholder `@Configuration` (or exclude `@Configuration` classes with zero custom logic / add one lightweight unit test asserting annotation contract) while verifying coverage failure triggers properly once executable code exists.
- **[Gradle configuration cache serialization breaks with `Exec` or custom hooks] ->** Capturing `Project` references inside task actions fails when `org.gradle.configuration-cache=true`. *Mitigation:* Declare `:frontend` tasks as typed `Exec` tasks configured exclusively at configuration time (no `doLast { exec {} }`) and avoid `subprojects {}` mutations.
- **[Windows vs. WSL `pnpm` invocation differences] ->** On Windows hosts outside WSL, `pnpm` executes as `pnpm.cmd`, whereas inside WSL it executes as `pnpm`. *Mitigation:* Follow repository convention running `./gradlew` inside WSL, and optionally select `pnpm.cmd` vs. `pnpm` via OS-name provider if a contributor launches `gradlew.bat` on native Windows (using `providers.systemProperty("os.name")` for configuration-cache safety).
- **[Conservative Pure Factory Isolation false positives/negatives] ->** Overly strict bytecode checks could block fluent builders or value instantiation, while overly relaxed checks miss violations. *Mitigation:* Start with explicit, unit-tested ArchUnit rule fixtures in `:test` demonstrating both an accepted pure factory method and a rejected mixed constructor/logic method, refining exemptions only via deliberate ADR or review.
- **[Editing `AGENTS.md` and `DESIGN.md` alters repository-wide guidance] ->** Contributors might expect bootstrap changes to touch only build files. *Mitigation:* Scope doc edits strictly to the legacy contradictions already resolved (`Guice`, `Pekko`, `HornetQ`, `:server`, mocked-DB integration wording, version-registry wording, and module count) in a dedicated isolated task slice.

## Migration Plan

1. Greenfield rollout — no live service, database, or external consumer exists.
2. Execute sequential build-foundation tasks first (`.gitignore`, Gradle wrapper, `gradle/libs.versions.toml`, `gradle.properties`, `settings.gradle.kts`, `build-logic` **Convention Plugin** definitions, `:parent`, and `:bom`).
3. Fan out module skeleton creation across independent module slices (`:common`, `:domain`, `:api`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, `:frontend`, plus legacy doc reconciliation).
4. Run `wsl ./gradlew check build` twice (cold cache + configuration-cache reuse verification) to prove compilation on the Java 25 toolchain, formatting, static analysis, JUnit 6 + ArchUnit, JaCoCo, and `:frontend` tasks all succeed.
5. Rollback (if ever needed before downstream changes land) is a standard `git revert` of the merge commit, with zero persisted state to unwind.

## Open Questions

- **In-force ADRs requiring supersession:** None (no `adr/` files exist prior to this change).
- **Foojay toolchain auto-download resolver:** This design assumes JDK 25 is already installed locally (discovered automatically by Gradle toolchains without hardcoding host paths) and in CI. Confirm during review if you also want the `org.gradle.toolchains.foojay-resolver-convention` settings plugin added so fresh machines without JDK 25 auto-download it.
- **`openspec/config.yaml` typo (`Gralde` -> `Gradle`):** Noted outside this change's task scope because planning instructions keep workflow config untouched unless explicitly requested; fix whenever convenient in a separate one-line edit.
- **Line-500 Checkstyle `FileLength` counting semantics:** Standard Checkstyle `FileLength` includes comments/blank lines unless configured with `fileExtensions` and paired with documentation; confirm if counting non-empty lines (`ignoreEmptyLines` where supported or standard `FileLength` max 500) is acceptable as the initial strict threshold.
