# code-quality-and-architecture-gates Specification

## Purpose

Enforce consistent formatting, source complexity limits, compile-time bug and **Null-Marked** null-safety checks, bytecode analysis, JUnit 6 test and JaCoCo coverage minimums, and ArchUnit structural and isolation invariants across handwritten Java modules via shared `build-logic` **Convention Plugin** rules.

## Requirements

### Requirement: Formatting and source metric limits apply to handwritten Java code
Each Java module SHALL apply shared Spotless (Google Java Format wrapped at 100 characters) and Checkstyle **Convention Plugin** rules enforcing a maximum of 500 source lines of code per class file, 50 source lines of code per method, cyclomatic complexity of 10 per method, and NPath complexity of 200 per method, while excluding generated sources under `build/generated`.

#### Scenario: Misformatted handwritten Java source fails verification
- **GIVEN** a handwritten Java file containing indentation outside Google Java Format or a line longer than 100 characters
- **WHEN** a contributor runs the module's verification task
- **THEN** Spotless fails the build and reports the offending file

#### Scenario: Handwritten Java method exceeds complexity or length threshold
- **GIVEN** a handwritten Java method that exceeds 50 source lines of code, cyclomatic complexity 10, or NPath complexity 200
- **WHEN** a contributor runs the module's verification task
- **THEN** Checkstyle fails the build and identifies the breached threshold

#### Scenario: Generated Java files are excluded from handwritten formatting and style rules
- **GIVEN** generated Java sources located under a module's `build/generated` directory
- **WHEN** a contributor runs the module's verification task
- **THEN** Spotless and Checkstyle skip those generated paths without raising failures

### Requirement: Compile-time bug, null-safety, and bytecode analysis guard Java modules
Each Java module SHALL enable Error Prone combined with NullAway against JSpecify **Null-Marked** package contracts and run SpotBugs static bytecode analysis via `build-logic`.

#### Scenario: Unmarked null crosses a non-null Java boundary
- **GIVEN** a handwritten Java package annotated as **Null-Marked** via `@NullMarked`
- **WHEN** compilation processes a method that passes or returns `null` without an explicit `@Nullable` declaration
- **THEN** compilation fails with a NullAway diagnostic

#### Scenario: Compiled class introduces a SpotBugs defect
- **GIVEN** a handwritten Java class containing a bug pattern flagged at the configured SpotBugs threshold
- **WHEN** a contributor runs the module's verification task
- **THEN** SpotBugs fails the build and produces an analysis report referencing the class

### Requirement: JUnit 6 execution and JaCoCo coverage minimums gate verification
Each Java module SHALL execute tests on the JUnit 6+ Platform and enforce JaCoCo verification minimums of 85% line coverage and 90% branch coverage across handwritten production classes, excluding generated sources and marker or empty configuration types containing no executable instructions.

#### Scenario: Production code falls below required line or branch coverage
- **GIVEN** a Java module with handwritten executable production methods covered below 85% of lines or 90% of branches by tests
- **WHEN** a contributor runs the coverage verification task
- **THEN** JaCoCo fails the build reporting the missed coverage ratio

#### Scenario: Empty bootstrap module satisfies coverage verification cleanly
- **GIVEN** a skeleton Java module containing only `@NullMarked` package metadata and an empty Spring **Module Configuration** class
- **WHEN** a contributor runs the module's verification task
- **THEN** test and coverage verification complete successfully without spurious empty-module failures

### Requirement: ArchUnit rules enforce DAG topology, module parity, and Null-Marked packages
The shared architecture test suite SHALL run on `archunit-junit6` and fail verification if handwritten production code introduces cyclic package dependencies, declares a class outside `org.larpconnect.merkhet.<module>` (**Package-to-Module Parity**), or omits `@NullMarked` on any package.

#### Scenario: Cyclic dependency between handwritten packages fails verification
- **GIVEN** two handwritten production packages whose classes reference each other directly or transitively
- **WHEN** the architecture test suite executes
- **THEN** the cycle-freedom rule fails and names the cyclic package slice

#### Scenario: Class declared outside its module root package fails verification
- **GIVEN** a handwritten Java class in `:domain` declared outside the `org.larpconnect.merkhet.domain` hierarchy
- **WHEN** the architecture test suite executes
- **THEN** the **Package-to-Module Parity** rule fails naming the misplaced class

### Requirement: ArchUnit rules enforce explicit Spring module composition
The shared architecture test suite SHALL verify that each library module exposes at most one public Spring **Module Configuration** class, never imports a sibling **Module Configuration** in production sources outside `:app` (the **Module Composition Root**), and never enables unrestricted cross-module classpath scanning.

#### Scenario: Library module imports a sibling module configuration in production code
- **GIVEN** a library module whose public **Module Configuration** uses `@Import` on another library module's **Module Configuration**
- **WHEN** the architecture test suite executes
- **THEN** the composition rule fails while continuing to permit `:app` to import sibling module configurations

### Requirement: ArchUnit rules enforce conservative Pure Factory Isolation
The shared architecture test suite SHALL enforce a conservative **Pure Factory Isolation** rule preventing handwritten production methods (excluding constructors, synthetic methods, Java `record` types, builders, generated classes, and exception instantiation) from combining `new` instantiation with unrelated collaborator invocations.

#### Scenario: Non-record method mixes object instantiation with collaborator work
- **GIVEN** a handwritten production method outside Java `record` types, generated classes, builders, and exception throws that instantiates a class via `new` and also invokes unrelated collaborator methods
- **WHEN** the architecture test suite executes
- **THEN** the **Pure Factory Isolation** rule fails naming the violating method
