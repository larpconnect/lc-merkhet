## Context

**Merkhet** applies its shared Java build configuration through the `build-logic` **Convention Plugin** (`merkhet.java-conventions.gradle.kts`), consumed by `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, and `:integration` (`merkhet.java-library`, `merkhet.spring-app`, `merkhet.integration-test`). All tool versions are centralized in `gradle/libs.versions.toml` (**Version Catalog**) per `ADR-0003` (`checkstyle 14.5.0`, `spotbugs 4.10.5`, `errorproneCore 2.53.0`, `nullaway 0.14.4`, `googleJavaFormat 2.0.0`, `spotlessPlugin 8.12.0`, `jacoco 0.8.16`).

### Prior Architectural Decisions Checked
All existing ADRs in `adr/` were reviewed (`ADR-0001` through `ADR-0010`; no ADR supersedes another):
- **In-force (`Accepted`)**: `ADR-0001` (Explicit Spring **Module Configuration**), `ADR-0002` (Twelve-Module Gradle DAG), `ADR-0003` (Centralize Versions in **Version Catalog** and Platforms). This design is fully coherent with all three and requires no supersession.
- **Proposed**: `ADR-0004` (JSpecify `@NullMarked` + NullAway), `ADR-0005` (ArchUnit JUnit 6), `ADR-0006` (Java OpenAPI server codegen in `:api`), `ADR-0007`–`ADR-0010`. This design strengthens `ADR-0004` with Error Prone nullness error checks and complements `ADR-0006` by isolating OpenAPI-generated compilation in `:api`.

### Current Gaps Identified in Codebase Inspection
1. `merkhet.java-conventions.gradle.kts` passes no `-Xlint` or `-Werror` or `-parameters` compiler flags to `JavaCompile`.
2. OpenAPI Generator `7.28.0` emits `import org.springframework.lang.Nullable;` in `api/build/generated/sources/openapi/.../HealthResponse.java`, which is `@Deprecated` in Spring Framework 7.1 (`Spring Boot 4.2`) and will fail `-Xlint:all -Werror` unless compiled in an isolated source set.
3. `spotless.java` lacks `shortenFullyQualifiedTypes()`, `importOrder()`, and `removeUnusedImports()`, and targets `src/*/java/**/*.java` instead of `src/**/*.java`.
4. `config/checkstyle/checkstyle.xml` lacks explicit `METHOD_DEF, CTOR_DEF` tokens on `MethodLength` and lacks the four `MatchXpath` rules (forbidding `LOGGER`/`LOG`, `@Singleton`, `*Impl` types, and >8 non-record parameters). Existing handwritten sources contain three `Logger` fields violating the rule (`JdbcDatabaseHealthCheck.LOG`, `JdbcPostGisReadinessCheck.LOG`, `EphemeralMtlsCertificates.LOGGER`).
5. Error Prone is missing explicit `isEnabled`, `disableAllWarnings = false`, and the five nullness error checks (`AddNullMarkedToPackageInfo`, `ParameterMissingNullable`, `RedundantNullCheck`, `FieldMissingNullable`, `ReturnMissingNullable`). `:test/src/test/java` contains intentional negative ArchUnit fixtures lacking `@NullMarked`.
6. `config/spotbugs/exclude.xml` excludes only `~.*\.generated(\..*)?` and lacks `*Generated*`, `EI_EXPOSE_REP2`, and test/step `OBL_UNSATISFIED_OBLIGATION`.
7. `jacocoTestReport` does not explicitly enable XML + HTML reports and does not exclude `**/org/larpconnect/merkhet/app/MerkhetApplication*`.

## Goals / Non-Goals

**Goals:**
- Enable all six Java quality gates by default on `./gradlew check`:
  1. `javac` linting (`-Xlint:all`, `-Werror`, `-Xlint:-processing`, `-Xlint:-classfile`, `-parameters`) on every handwritten Java compile task.
  2. Spotless with Google Java Format (`2.0.0`), `shortenFullyQualifiedTypes()`, `importOrder()`, and `removeUnusedImports()`.
  3. Checkstyle (`14.5.0`, `fileExtensions="java"`, `maxWarnings = 0`) keeping the 8 existing Java checks plus the 4 new `MatchXpath` rules adapted for Spring Boot.
  4. Error Prone (`2.53.0`) + NullAway (`0.14.4`) with the 5 explicit nullness checks set to `ERROR`.
  5. SpotBugs (`4.10.5`, `Effort.MAX`, `Confidence.DEFAULT`, `ignoreFailures = false`, XML/HTML reports) with Merkhet-safe exclusions that preserve `DMI_CONSTANT_DB_PASSWORD`.
  6. JaCoCo (`0.8.16`, XML + HTML reports, 85% line / 90% branch) excluding generated code and `MerkhetApplication*`.
- Isolate `:api`'s OpenAPI-generated Java compilation into a dedicated Gradle source set (`generated`) so generated code compiles cleanly with `-parameters` and without `-Werror` while handwritten `:api` code stays under strict `-Xlint:all -Werror`.
- Bring all existing handwritten Java files into full compliance so `./gradlew check build` passes cleanly with configuration cache enabled.

**Non-Goals:**
- Downgrading any tool version already pinned in `gradle/libs.versions.toml` (`ADR-0003`, `AGENTS.md` §3).
- Applying Checkstyle `LineLength` to XML/properties resources (e.g., `logback-spring.xml` redaction regexes).
- Suppressing `DMI_CONSTANT_DB_PASSWORD` in SpotBugs (would violate `repository-secret-hygiene`).
- Introducing legacy Guice or Pekko references (`ActorRef`, `njall`, `Scopes.SINGLETON`).

## Architecture & Build Pipeline (C4 Component View)

The C4 Component diagram below shows how the shared **Convention Plugin** enforces all six Java quality gates during Gradle verification, and how `:api` isolates generated **Contract-First API** compilation from handwritten compilation.

```mermaid
flowchart TB
    Dev["Contributor / GitHub Actions<br/>[Person / CI System]<br/>Runs ./gradlew check build"]

    subgraph GradleBuild["Merkhet Gradle Multi-Module Build [Container: Gradle 9.9 / Java 25]"]
        Conv["merkhet.java-conventions<br/>[Component: Convention Plugin]<br/>Wires javac lint, Spotless, Checkstyle,<br/>Error Prone + NullAway, SpotBugs, JaCoCo"]

        subgraph ApiModule[":api Module [Container: Java Library]"]
            OAGen["openApiGenerate<br/>[Component: OpenAPI Generator]<br/>Emits Java into build/generated"]
            GenSS["generated SourceSet<br/>[Component: compileGeneratedJava]<br/>Compiles generated sources with -parameters<br/>(no -Werror, no Error Prone/Checkstyle/SpotBugs)"]
            ApiMain["main SourceSet<br/>[Component: Handwritten :api Java]<br/>Strict -Xlint:all -Werror + all 6 gates"]
        end

        OtherMods["Other Java Modules<br/>(:common, :domain, :persistence,<br/>:messaging, :app, :test, :integration)<br/>[Component: Handwritten Sources]<br/>Strict -Xlint:all -Werror + all 6 gates"]

        Configs["Shared Quality Configs<br/>[Component: Repository Files]<br/>config/checkstyle/checkstyle.xml<br/>config/spotbugs/exclude.xml"]
    end

    Dev -- "Executes check / build" --> Conv
    Conv -- "Applies 6 gates to" --> ApiMain
    Conv -- "Applies 6 gates to" --> OtherMods
    Conv -- "Reads rules & exclusions from" --> Configs
    OAGen -- "Generates sources for" --> GenSS
    GenSS -- "Publishes compiled classes to main output & classpath" --> ApiMain
    ApiMain -- "Exports combined apiElements jar/classes to" --> OtherMods
```

## Decisions

### Decision 1: Dedicated `generated` Source Set in `:api` for OpenAPI Codegen
- **Choice**: Define a `generated` Gradle source set in `api/build.gradle.kts` backed by `openApiGenerate`'s output directory (`build/generated/sources/openapi/src/main/java`). Configure `compileGeneratedJava` with `-parameters` (removing `-Xlint:all`/`-Werror` and disabling Error Prone) and disable `checkstyleGenerated` and `spotbugsGenerated`. Attach `generated`'s compiled classes directory to `sourceSets.main.get().output` (built by `compileGeneratedJava`) and add `generated.output` to `main`'s compile classpath.
- **Rationale**: OpenAPI Generator `7.28.0` emits `import org.springframework.lang.Nullable;` (deprecated in Spring Framework 7.1). Isolating generated compilation keeps strict `-Xlint:all -Werror` on every handwritten Java file—including `ApiConfiguration.java`—while ensuring `:app`, `:integration`, `:api` tests, and `:api`'s published JAR automatically consume generated classes via standard Gradle `apiElements`/`runtimeElements` with zero duplicate JAR entries.
- **Alternatives Considered**:
  - *Relax `-Xlint:-deprecation` on `:api`'s `compileJava`*: Weakens deprecation enforcement on handwritten `:api` classes.
  - *Regex post-processing of generated Java*: Fragile across OpenAPI Generator upgrades and breaks when new generator warnings appear.

### Decision 2: Strict `javac` Lint Flags in `merkhet.java-conventions.gradle.kts`
- **Choice**: Configure every `JavaCompile` task with `options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror", "-Xlint:-processing", "-Xlint:-classfile", "-parameters"))`. Only `:api`'s `compileGeneratedJava` strips `-Xlint:all`/`-Werror`.
- **Rationale**: `-Xlint:all -Werror` prevents silent accumulation of unchecked, rawtypes, deprecation, fallthrough, and `this-escape` warnings; `-Xlint:-processing` avoids noisy unclaimed-annotation warnings from Spring/Jakarta annotations; `-Xlint:-classfile` avoids third-party bytecode attribute warnings; `-parameters` preserves parameter names for Spring MVC, Jackson, and JUnit.

### Decision 3: Checkstyle Merge & Spring Adaptation
- **Choice**: Keep `fileExtensions="java"` and all 8 existing checks (`UnusedImports`, `RedundantImport`, `NeedBraces`, `ModifierOrder`, `RedundantModifier`, `EmptyBlock`, `OneStatementPerLine`, `EqualsHashCode`) in `config/checkstyle/checkstyle.xml`; add explicit `tokens` `METHOD_DEF, CTOR_DEF` to `MethodLength`; and add four `MatchXpath` checks:
  1. Forbid `Logger` variables named `LOGGER` or `LOG` (use `logger`).
  2. Forbid `@Singleton` on `CLASS_DEF`, `RECORD_DEF`, and `INTERFACE_DEF` with a Spring-aligned message directing developers to configure bean scoping via `@Bean` methods in a module's **Module Configuration** (`ADR-0001`).
  3. Forbid type names ending in `Impl` (case-insensitive; use `Default<InterfaceName>` or a descriptive name).
  4. Limit non-record methods and constructors to at most 8 parameters.
- **Rationale**: Preserves existing safety checks, prevents XML redaction regexes in `logback-spring.xml` from tripping `LineLength`, and eliminates legacy Guice terminology while enforcing the same architectural intent in Spring Boot.

### Decision 4: Spotless Google Java Format + Import/Type Normalization
- **Choice**: Configure `spotless.java` with `target("src/**/*.java")`, `targetExclude("build/generated/**")`, `googleJavaFormat(libs.findVersion("googleJavaFormat").get().requiredVersion)`, `shortenFullyQualifiedTypes()`, `importOrder()`, and `removeUnusedImports()`.
- **Rationale**: Automatically keeps imports sorted, minimal, and free of redundant fully qualified class names on top of Google Java Format `2.0.0`.

### Decision 5: Error Prone Nullness Error Checks & `:test` Negative Fixture Scope
- **Choice**: Explicitly configure `options.errorprone` in `merkhet.java-conventions.gradle.kts` with `isEnabled.set(true)`, `disableAllWarnings.set(false)`, `disableWarningsInGeneratedCode.set(true)`, and `error("AddNullMarkedToPackageInfo", "ParameterMissingNullable", "RedundantNullCheck", "FieldMissingNullable", "ReturnMissingNullable")` alongside existing NullAway JSpecify `ERROR` enforcement. Drop legacy Pekko `Immutable:KnownImmutable`. In `test/build.gradle.kts`, scope `compileTestJava`'s `options.errorprone.excludedPaths` to also exclude `:test`'s intentional negative ArchUnit fixture packages (`test/fixtures`, `org/springframework`, `org/testcontainers`) if `AddNullMarkedToPackageInfo` or nullness checks flag intentionally unmarked fixtures.
- **Rationale**: Complements NullAway with Error Prone's static nullness checks (`RedundantNullCheck` enforces `AGENTS.md` §7 rule 2 against redundant null checks on non-null references) without breaking `:test`'s negative ArchUnit fixtures.

### Decision 6: SpotBugs Exclusions Preserving Secret Hygiene
- **Choice**: Explicitly set `ignoreFailures.set(false)`, `effort.set(Effort.MAX)`, `reportLevel.set(Confidence.DEFAULT)`, and XML/HTML reports in `merkhet.java-conventions.gradle.kts`. Update `config/spotbugs/exclude.xml` to exclude `~.*Generated.*`, `~.*\.generated\..*`, `EI_EXPOSE_REP2` (Spring constructor injection false positives), and `OBL_UNSATISFIED_OBLIGATION` on `~.*(Test|Steps).*`. Intentionally omit legacy `com.larpconnect.njall..*Command.*` and intentionally **do not** exclude `DMI_CONSTANT_DB_PASSWORD`.
- **Rationale**: Eliminates common Spring DI and test-mock false positives while keeping SpotBugs actively guarding against hardcoded database passwords in both production and test code.

### Decision 7: JaCoCo Reports & Entrypoint Exclusion
- **Choice**: Explicitly enable XML and HTML reports on `jacocoTestReport`, keep 85% line / 90% branch minimums in `jacocoTestCoverageVerification` wired to `check`, and exclude `**/org/larpconnect/merkhet/app/MerkhetApplication*` from `filteredMainClasses` (or a dedicated `jacocoExcludeList` applied to both `jacocoTestReport` and `jacocoTestCoverageVerification`).
- **Rationale**: Matches the requested XML/HTML reporting for CI consumption and avoids forcing synthetic tests around Spring Boot's one-line `SpringApplication.run(...)` entrypoint.

## Risks / Trade-offs

- **Spotless step interaction (`googleJavaFormat` + `importOrder`)** -> Verify idempotency by running `spotlessApply` followed by `spotlessCheck` across all modules; adjust step ordering if Spotless 8.12.0 + Google Java Format 2.0.0 conflict on static import spacing.
- **New `-Xlint:all -Werror` or Error Prone diagnostics in existing Java files** -> Fix surfaced warnings incrementally per module (`:common`, `:domain`, `:api`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`), verifying each module with targeted `./gradlew :<module>:check` before running the full build.
- **Gradle configuration cache compatibility with `:api`'s `generated` source set** -> Wire `compileGeneratedJava` and `sourceSets.main.output.dir` using lazy Gradle `Provider`s (`openApiGenerateTask.map { ... }`) and verify with a warm second `./gradlew check` run that the configuration cache is reused cleanly.
- **Checkstyle `MatchXpath` syntax under Checkstyle 14.5.0** -> Verify XPath 2.0 functions (`ends-with`, `lower-case`) and `//(METHOD_DEF | CTOR_DEF)` expression parse cleanly under Checkstyle 14.5.0; if Checkstyle 14's Saxon XPath engine requires expanding `(//METHOD_DEF | //CTOR_DEF)`, adjust the XPath query while preserving identical semantics.

## Migration Plan

1. Update shared quality configs (`config/checkstyle/checkstyle.xml`, `config/spotbugs/exclude.xml`) and `build-logic` (`merkhet.java-conventions.gradle.kts`) plus `api/build.gradle.kts` (and `test/build.gradle.kts` if needed for negative ArchUnit fixtures).
2. Rename existing `LOG`/`LOGGER` fields (`JdbcDatabaseHealthCheck`, `JdbcPostGisReadinessCheck`, `EphemeralMtlsCertificates`) to `logger` and remediate any newly surfaced `javac`, Error Prone, Checkstyle, or SpotBugs diagnostics across modules.
3. Run `./gradlew spotlessApply` to normalize formatting/imports, then verify `./gradlew check build` (cold and warm for configuration-cache reuse).
4. **Rollback**: Pure build-configuration and internal source-cleanup change with zero schema or API wire changes; reverting the commit restores prior build settings cleanly.

## Open Questions

- None. All three design branches (isolating `:api` OpenAPI-generated compilation, adapting legacy `njall`/Guice/Pekko rules while retaining `DMI_CONSTANT_DB_PASSWORD`, and preserving the existing 8 Checkstyle checks with `fileExtensions="java"`) were resolved prior to drafting. No in-force ADR requires supersession; the new `:api` isolated generated-code compilation pattern will be captured as `ADR-0011` in the `adr` step.
