## 1. Shared Quality Configs and Convention Plugin [SEQ]

- [x] 1.1 `[SEQ]` Update `config/checkstyle/checkstyle.xml` to keep `fileExtensions="java"` and all 8 existing Java checks, add `tokens="METHOD_DEF, CTOR_DEF"` to `MethodLength`, and add the four `MatchXpath` rules forbidding `Logger` variables named `LOGGER`/`LOG`, `@Singleton` type annotations (with a Spring **Module Configuration** message), type names ending in `Impl`, and non-record methods/constructors with more than 8 parameters
- [x] 1.2 `[SEQ]` Update `config/spotbugs/exclude.xml` to exclude `~.*Generated.*`, `~.*\.generated\..*`, `EI_EXPOSE_REP2`, and `OBL_UNSATISFIED_OBLIGATION` on `~.*(Test|Steps).*` while intentionally keeping `DMI_CONSTANT_DB_PASSWORD` active (and omitting legacy Pekko/njall entries)
- [x] 1.3 `[SEQ]` Update `build-logic/src/main/kotlin/merkhet.java-conventions.gradle.kts` to enable: (a) `JavaCompile` args `-Xlint:all`, `-Werror`, `-Xlint:-processing`, `-Xlint:-classfile`, `-parameters`; (b) Spotless `target("src/**/*.java")` with `shortenFullyQualifiedTypes()`, `importOrder()`, and `removeUnusedImports()` after `googleJavaFormat(...)`; (c) Error Prone `isEnabled = true`, `disableAllWarnings = false`, `disableWarningsInGeneratedCode = true`, and `error("AddNullMarkedToPackageInfo", "ParameterMissingNullable", "RedundantNullCheck", "FieldMissingNullable", "ReturnMissingNullable")` alongside NullAway; (d) SpotBugs `ignoreFailures = false`, `Effort.MAX`, `Confidence.DEFAULT`, XML/HTML reports; and (e) JaCoCo XML + HTML reports and `**/org/larpconnect/merkhet/app/MerkhetApplication*` exclusion
- [x] 1.4 `[SEQ]` Update `api/build.gradle.kts` per `ADR-0011` to compile `openApiGenerate` output in a dedicated `generated` Gradle source set (keeping `-parameters`, removing `-Xlint:all`/`-Werror`, disabling Error Prone/Checkstyle/SpotBugs on `generated`), attach `generated` classes cleanly to `sourceSets.main` output and compile classpath, and keep handwritten `:api` sources strictly under `-Xlint:all -Werror`
- [x] 1.5 `[SEQ]` Scope `test/build.gradle.kts` `compileTestJava` Error Prone `excludedPaths` only as needed for `:test`'s intentional unmarked ArchUnit negative fixtures (`test/fixtures`, `org/springframework`, `org/testcontainers`) without weakening Error Prone on real `:test` production or test classes

## 2. Core Library Module Compliance (`:common`, `:domain`, `:persistence`, `:messaging`)

- [x] 2.1 Rename `LOG` to `logger` in `persistence/src/main/java/org/larpconnect/merkhet/persistence/health/JdbcDatabaseHealthCheck.java` and `JdbcPostGisReadinessCheck.java`
- [x] 2.2 Resolve any newly surfaced `javac` `-Xlint:all -Werror`, Spotless, Checkstyle, Error Prone, SpotBugs, or JaCoCo diagnostics across `:common`, `:domain`, `:persistence`, and `:messaging`, and verify `./gradlew :common:check :domain:check :persistence:check :messaging:check` passes

## 3. API, Application, and Test Library Compliance (`:api`, `:app`, `:test`)

- [x] 3.1 Resolve any newly surfaced `javac` `-Xlint:all -Werror`, Spotless, Checkstyle, Error Prone, SpotBugs, or JaCoCo diagnostics across `:api`, `:app`, and `:test`
- [x] 3.2 Verify `./gradlew :api:check :app:check :test:check` passes and confirms `:api` exports `org.larpconnect.merkhet.api.generated.*` to `:app`, JaCoCo generates both XML and HTML reports, and `MerkhetApplication*` is excluded from `:app` JaCoCo verification

## 4. Integration Module Compliance (`:integration`)

- [x] 4.1 Rename `LOGGER` to `logger` in `integration/src/test/java/org/larpconnect/merkhet/integration/steps/EphemeralMtlsCertificates.java`
- [x] 4.2 Resolve any newly surfaced `javac` `-Xlint:all -Werror`, Spotless, Checkstyle, Error Prone, or SpotBugs diagnostics in `:integration`, and verify `./gradlew :integration:check` passes all ArchUnit and Cucumber + Testcontainers scenarios

## 5. End-to-End Verification and OpenSpec Validation [SEQ]

- [x] 5.1 `[SEQ]` Verify Spotless formatting idempotency (`./gradlew spotlessApply` followed immediately by `./gradlew spotlessCheck` with zero diff) and confirm SpotBugs XML/HTML and JaCoCo XML/HTML reports are generated across Java modules
- [x] 5.2 `[SEQ]` Run full `./gradlew check build` and a warm `./gradlew check` verifying Gradle configuration-cache reuse and zero failures across all six Java quality gates, ArchUnit, frontend, and integration tests
- [x] 5.3 `[SEQ]` Run `openspec validate harden-java-quality-gates --type change --strict` and confirm zero errors or warnings before archiving
