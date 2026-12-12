## MODIFIED Requirements

### Requirement: Formatting and source metric limits apply to handwritten Java code
Each Java module SHALL apply shared Spotless (Google Java Format at 100 characters with `shortenFullyQualifiedTypes()`, `importOrder()`, and `removeUnusedImports()`) and Checkstyle **Convention Plugin** rules (`fileExtensions="java"`, `maxWarnings = 0`, `isIgnoreFailures = false`) enforcing class/method limits, complexity caps, and naming/parameter guardrails while excluding generated sources under `build/generated`.

#### Scenario: Misformatted handwritten Java source fails verification
- **GIVEN** a handwritten Java file containing indentation outside Google Java Format or a line longer than 100 characters
- **WHEN** a contributor runs the module's verification task
- **THEN** Spotless fails the build and reports the offending file

#### Scenario: Spotless normalizes imports and fully qualified types
- **GIVEN** a handwritten Java file under `src/**/*.java` containing unused imports, out-of-order imports, or unnecessary fully qualified type references
- **WHEN** a contributor runs Spotless check or apply on the module
- **THEN** Spotless rejects the unnormalized file during `check` and normalizes imports and types during `spotlessApply`

#### Scenario: Handwritten Java method exceeds complexity or length threshold
- **GIVEN** a handwritten Java method or constructor (`METHOD_DEF`, `CTOR_DEF`) that exceeds 50 source lines of code, cyclomatic complexity 10, or NPath complexity 200
- **WHEN** a contributor runs the module's verification task
- **THEN** Checkstyle fails the build and identifies the breached threshold

#### Scenario: Checkstyle rejects disallowed logger names, Impl suffixes, Singleton annotations, and excess parameters
- **GIVEN** a handwritten Java file that declares a `Logger` variable named `LOGGER` or `LOG`, annotates a type with `@Singleton`, names a type ending in `Impl`, or declares more than 8 parameters on a non-record method or constructor
- **WHEN** a contributor runs the module's verification task
- **THEN** Checkstyle fails the build with an error identifying the violated naming, Spring bean-scoping, or parameter-count rule

#### Scenario: Generated Java files are excluded from handwritten formatting and style rules
- **GIVEN** generated Java sources located under a module's `build/generated` directory
- **WHEN** a contributor runs the module's verification task
- **THEN** Spotless and Checkstyle skip those generated paths without raising failures

### Requirement: Compile-time bug, null-safety, and bytecode analysis guard Java modules
Each Java module SHALL compile handwritten sources with `javac` `-Xlint:all -Werror -Xlint:-processing -Xlint:-classfile -parameters`, run Error Prone (with nullness checks elevated to errors) and NullAway against **Null-Marked** contracts, and run SpotBugs (`Effort.MAX`, `ignoreFailures = false`, XML/HTML reports) while compiling `:api` OpenAPI-generated sources in a dedicated source set without `-Werror`.

#### Scenario: Handwritten Java compiler warning fails build under javac lint
- **GIVEN** a handwritten Java source file containing an unchecked cast, deprecation usage, or other `-Xlint:all` warning outside `-Xlint:-processing` and `-Xlint:-classfile`
- **WHEN** a contributor compiles the module
- **THEN** `javac` fails compilation because `-Werror` is active and parameter metadata is retained via `-parameters`

#### Scenario: OpenAPI generated sources compile in an isolated api source set
- **GIVEN** OpenAPI-generated **Contract-First API** sources in `:api` under `build/generated/sources/openapi` containing upstream deprecated Spring imports
- **WHEN** a contributor compiles and checks `:api`
- **THEN** the dedicated generated source set compiles with `-parameters` without `-Werror`, its classes are packaged into `:api` and visible to consumers, and handwritten `:api` Java sources remain compiled with strict `-Xlint:all -Werror`

#### Scenario: Unmarked null crosses a non-null Java boundary
- **GIVEN** a handwritten Java package annotated as **Null-Marked** via `@NullMarked`
- **WHEN** compilation processes a method that passes or returns `null` without an explicit `@Nullable` declaration
- **THEN** compilation fails with a NullAway diagnostic

#### Scenario: Error Prone nullness checks and SpotBugs exclusion rules guard handwritten code
- **GIVEN** handwritten Java sources compiled and analyzed across **Merkhet** modules (excluding generated sources and `:test`'s intentional unmarked ArchUnit fixtures)
- **WHEN** Error Prone (`AddNullMarkedToPackageInfo`, `ParameterMissingNullable`, `RedundantNullCheck`, `FieldMissingNullable`, `ReturnMissingNullable`) and SpotBugs (`config/spotbugs/exclude.xml`) run
- **THEN** Error Prone fails compilation on any listed nullness error, SpotBugs excludes `*Generated*`, `*.generated.*`, `EI_EXPOSE_REP2`, and test/step `OBL_UNSATISFIED_OBLIGATION`, and SpotBugs keeps `DMI_CONSTANT_DB_PASSWORD` active to catch hardcoded database passwords

#### Scenario: Compiled class introduces a SpotBugs defect
- **GIVEN** a handwritten Java class containing a bug pattern flagged at the configured SpotBugs threshold
- **WHEN** a contributor runs the module's verification task
- **THEN** SpotBugs fails the build and produces XML and HTML analysis reports referencing the class

### Requirement: JUnit 6 execution and JaCoCo coverage minimums gate verification
Each Java module SHALL execute tests on the JUnit 6+ Platform, generate both XML and HTML JaCoCo reports, and enforce JaCoCo verification minimums of 85% line coverage and 90% branch coverage on `check` across handwritten production classes, excluding generated sources, `MerkhetApplication*`, and empty configuration types.

#### Scenario: Production code falls below required line or branch coverage
- **GIVEN** a Java module with handwritten executable production methods covered below 85% of lines or 90% of branches by tests
- **WHEN** a contributor runs the coverage verification task
- **THEN** JaCoCo fails the build reporting the missed coverage ratio

#### Scenario: Empty bootstrap module satisfies coverage verification cleanly
- **GIVEN** a skeleton Java module containing only `@NullMarked` package metadata and an empty Spring **Module Configuration** class
- **WHEN** a contributor runs the module's verification task
- **THEN** test and coverage verification complete successfully without spurious empty-module failures

#### Scenario: JaCoCo emits XML and HTML reports and excludes the application entrypoint
- **GIVEN** a contributor runs `check` across Java modules including `:app`
- **WHEN** `jacocoTestReport` and `jacocoTestCoverageVerification` execute
- **THEN** both XML and HTML JaCoCo reports are generated and `org.larpconnect.merkhet.app.MerkhetApplication*` is excluded from report and threshold calculations
