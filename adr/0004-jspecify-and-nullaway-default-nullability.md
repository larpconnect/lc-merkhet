# ADR-0004: Enforce Default Non-Nullability with JSpecify Null-Marked Contracts and NullAway

- Status: Proposed
- Date: 2026-12-10

## Context and Problem Statement

`AGENTS.md` requires Java parameters to be non-null by default without defensive null checks unless explicitly marked nullable. Without a standardized annotation vocabulary and compile-time verifier, nullability contracts drift silently and conflict across framework boundaries.

## Considered Options

- Annotate every handwritten production package with JSpecify `@NullMarked` (marking exceptions with `@Nullable`) and enforce at compile time via Error Prone with NullAway in JSpecify mode
- Use legacy JSR-305 `@ParametersAreNonnullByDefault` annotations checked by SpotBugs
- Rely solely on code review without compile-time nullability analysis

## Decision Outcome

Chosen option: "Annotate every handwritten production package with JSpecify `@NullMarked` (marking exceptions with `@Nullable`) and enforce at compile time via Error Prone with NullAway in JSpecify mode", because Spring Framework 7 and Spring Boot 4 standardize on JSpecify and NullAway enforces package-level **Null-Marked** guarantees inside `javac` with minimal build overhead.

### Consequences

- Good, because nullability contracts stay consistent across **Merkhet** code and Spring Boot 4 APIs without deprecated JSR-305 split-package issues.
- Good, because unintended `null` assignments, arguments, or returns fail compilation immediately rather than at runtime.
- Bad, because every new handwritten Java package requires a `package-info.java` annotated with `@NullMarked`.
- Bad, because NullAway may lag slightly on bleeding-edge Java language syntax during future JDK upgrades (mitigated by targeting Java 25 LTS).
- Follow-up: Verify every handwritten production package carries `@NullMarked` via an ArchUnit rule; confirm acceptance during review of `bootstrap-build-and-modules`.
