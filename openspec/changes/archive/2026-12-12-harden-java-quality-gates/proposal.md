## Why

**Merkhet** already wires Checkstyle, Error Prone, SpotBugs, Spotless, and JaCoCo into its shared **Convention Plugin**, but several concrete static-analysis safeguards are still missing: strict `javac` linting (`-Xlint:all -Werror -parameters`), Spotless import/type normalization, Checkstyle naming and parameter-count guardrails (`logger` naming, banning `*Impl` and `@Singleton`, max 8 parameters), explicit Error Prone nullness checks, refined SpotBugs filters, and JaCoCo XML/HTML reporting with entrypoint exclusion. Tightening all six Java quality gates now—before Milestone 1 domain and persistence code grows—prevents style drift, silent compiler warnings, and nullability regressions across every module.

## What Changes

- **Strict `javac` linting (`-Xlint:all -Werror`) across handwritten Java**: Configure `JavaCompile` in `build-logic` (`merkhet.java-conventions.gradle.kts`) with `-Xlint:all`, `-Werror`, `-Xlint:-processing`, `-Xlint:-classfile`, and `-parameters` so compiler warnings fail the build by default across all handwritten sources.
- **Isolate OpenAPI-generated Java compilation in `:api`**: Compile OpenAPI-generated sources for the **Contract-First API** in a dedicated Gradle source set/task inside `:api` (with `-parameters` and without `-Werror`), keeping strict `-Xlint:all -Werror` on all handwritten Java in `:api` and every other module without failing on upstream generator deprecation warnings (`org.springframework.lang.Nullable`).
- **Harden Checkstyle (`config/checkstyle/checkstyle.xml`)**: Preserve the existing 8 Java checks and `fileExtensions="java"`, add explicit `METHOD_DEF, CTOR_DEF` tokens on `MethodLength`, and add four custom `MatchXpath` rules:
  - Forbid `Logger` variables named `LOGGER` or `LOG` (require `logger`).
  - Forbid `@Singleton` on types (adapted for Spring: declare bean scoping via `@Bean` methods in a module's **Module Configuration**).
  - Forbid type declarations ending in `Impl` (case-insensitive; use `Default<InterfaceName>` or a descriptive domain name).
  - Enforce a maximum of 8 parameters on non-record methods and constructors.
- **Normalize Spotless Java formatting**: Extend `spotless.java` (retaining the **Version Catalog** Google Java Format version `2.0.0`) with `shortenFullyQualifiedTypes()`, `importOrder()`, and `removeUnusedImports()` targeting handwritten Java sources under `src/**/*.java` while excluding `build/generated/**`.
- **Harden Error Prone nullness checks**: Explicitly enable `isEnabled = true`, `disableAllWarnings = false`, `disableWarningsInGeneratedCode = true`, and elevate `AddNullMarkedToPackageInfo`, `ParameterMissingNullable`, `RedundantNullCheck`, `FieldMissingNullable`, and `ReturnMissingNullable` to `ERROR` alongside existing **Null-Marked** NullAway enforcement (dropping legacy Pekko options and keeping `:test`'s intentional negative ArchUnit fixtures cleanly scoped).
- **Refine SpotBugs exclusions (`config/spotbugs/exclude.xml`)**: Keep `ignoreFailures = false`, `Effort.MAX`, XML/HTML reports, and the **Version Catalog** SpotBugs version (`4.10.5`); exclude `*Generated*`, `*.generated.*`, `EI_EXPOSE_REP2` (Spring constructor injection false positives), and `OBL_UNSATISFIED_OBLIGATION` on `.*(Test|Steps).*` while intentionally keeping `DMI_CONSTANT_DB_PASSWORD` active to uphold zero hardcoded passwords even in tests.
- **Complete JaCoCo reporting and entrypoint exclusion**: Explicitly enable XML and HTML reports on `jacocoTestReport`, keep 85% line / 90% branch enforcement wired into `check`, and exclude `**/org/larpconnect/merkhet/app/MerkhetApplication*` (adapted from the legacy `ServerApp*` exclusion) from coverage reports and verification.
- **Bring existing handwritten Java into compliance**: Rename existing `LOG`/`LOGGER` fields in `:persistence` (`JdbcDatabaseHealthCheck`, `JdbcPostGisReadinessCheck`) and `:integration` (`EphemeralMtlsCertificates`) to `logger`, and resolve any new `-Xlint:all -Werror`, Spotless, Checkstyle, Error Prone, or SpotBugs diagnostics across all modules.

## Capabilities

### New Capabilities
<!-- None; this change hardens existing build-wide Java code quality gates rather than introducing a separate capability. -->

### Modified Capabilities
- `code-quality-and-architecture-gates`: Add mandatory `javac` `-Xlint:all -Werror -parameters` linting (with isolated generated-code compilation in `:api`), Spotless import/type cleanup steps, Checkstyle `MatchXpath` naming/annotation/parameter rules, explicit Error Prone nullness error checks, refined SpotBugs exclusion policy (retaining `DMI_CONSTANT_DB_PASSWORD`), and JaCoCo XML/HTML reporting with `MerkhetApplication*` exclusion.

## Impact

- **Build logic & config**: `build-logic/src/main/kotlin/merkhet.java-conventions.gradle.kts`, `api/build.gradle.kts`, `test/build.gradle.kts` (if needed for negative ArchUnit fixtures), `config/checkstyle/checkstyle.xml`, `config/spotbugs/exclude.xml`.
- **Handwritten Java sources**: Existing `LOG`/`LOGGER` declarations in `persistence/` and `integration/`, plus any diagnostics surfaced across `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, and `:integration` once stricter `javac`, Error Prone, Checkstyle, and Spotless rules run.
- **Tool versions**: Preserves the newer stable versions already pinned in `gradle/libs.versions.toml` (`checkstyle 14.5.0`, `spotbugs 4.10.5`, `errorproneCore 2.53.0`, `googleJavaFormat 2.0.0`, `jacoco 0.8.16`, `spotlessPlugin 8.12.0`).
- **Verification**: Full `./gradlew check build` passes with all six gates enabled and enforced by default; no runtime container or API payload changes.
