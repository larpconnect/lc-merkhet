# ADR-0005: Use archunit-junit6 for Structural Checks and Conservative Behavioral Isolation Guards

- Status: Proposed
- Date: 2026-12-10

## Context and Problem Statement

**Merkhet** mandates JUnit 6.1+ together with automated architectural enforcement covering acyclic package dependencies, **Package-to-Module Parity**, explicit Spring wiring, **Pure Factory Isolation**, and **IOSP-Lite**. Legacy `archunit-junit5` targets JUnit Platform 1.x rather than JUnit 6, and full semantic **IOSP-Lite** cannot be inferred reliably from bytecode alone without high false-positive rates before real domain services exist.

## Considered Options

- Run reusable rules in `:test` on `com.tngtech.archunit:archunit-junit6` (`1.5+`) enforcing strict structural invariants plus a conservative **Pure Factory Isolation** guard, while enforcing full semantic **IOSP-Lite** separation via code review and Checkstyle complexity gates
- Build an aggressive custom bytecode analyzer attempting to enforce full semantic **IOSP-Lite** on day one
- Defer all ArchUnit rules until domain services appear in Milestone 2

## Decision Outcome

Chosen option: "Run reusable rules in `:test` on `com.tngtech.archunit:archunit-junit6` (`1.5+`) enforcing strict structural invariants plus a conservative **Pure Factory Isolation** guard, while enforcing full semantic **IOSP-Lite** separation via code review and Checkstyle complexity gates", because `archunit-junit6` runs natively on JUnit 6 and separating deterministic structural checks from subjective semantic orchestration prevents brittle suppressions while keeping hard guardrails active from commit one.

### Consequences

- Good, because package cycles, misplaced root packages, missing `@NullMarked` package annotations, invalid Spring **Module Configuration** imports, broad scanning, and mixed constructor/collaborator methods fail unit tests automatically.
- Good, because `:test` centralizes rule definitions with dedicated positive and negative fixture tests.
- Bad, because subtle semantic **IOSP-Lite** violations (for example mixing domain conditionals with collaborator orchestration without invoking `new`) are not caught automatically by bytecode rules alone and remain a review responsibility.
- Follow-up: Revisit tightening **IOSP-Lite** automation once Milestone 2 introduces real service classes; confirm acceptance during review of `bootstrap-build-and-modules`.
