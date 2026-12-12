# ADR-0011: Isolate Generated Java Sources Into a Dedicated Gradle Source Set

- Status: Proposed
- Date: 2026-12-12

## Context and Problem Statement

Enabling strict `javac` linting (`-Xlint:all`, `-Werror`, `-Xlint:-processing`, `-Xlint:-classfile`, `-parameters`) in `build-logic` (`merkhet.java-conventions.gradle.kts`) enforces warning-free compilation across all handwritten Java code. However, upstream code generators such as OpenAPI Generator `7.28.0` in `:api` emit constructs outside **Merkhet**'s control—such as `import org.springframework.lang.Nullable;`, which is `@Deprecated` in Spring Framework 7.1 (`Spring Boot 4.2`). Compiling generated and handwritten sources in the same `compileJava` task forces an undesirable choice between failing the build on generator output or weakening `-Werror` on handwritten sources.

## Considered Options

- Compile generated Java sources in a dedicated Gradle `generated` source set (with `-parameters`, without `-Xlint:all`/`-Werror`, Error Prone, Checkstyle, or SpotBugs) and attach its compiled classes directory to `sourceSets.main` output and compile classpath
- Disable `-Xlint:-deprecation` (or `-Werror`) on `:api`'s shared `compileJava` task
- Post-process generated Java source files with regex scripts before `compileJava`

## Decision Outcome

Chosen option: "Compile generated Java sources in a dedicated Gradle `generated` source set (with `-parameters`, without `-Xlint:all`/`-Werror`, Error Prone, Checkstyle, or SpotBugs) and attach its compiled classes directory to `sourceSets.main` output and compile classpath", because it preserves strict `-Xlint:all -Werror` compilation on every handwritten Java file in the repository while allowing upstream **Contract-First API** generators to evolve without brittle source-rewriting scripts.

### Consequences

- Good, because all handwritten Java across `:api` and every sibling module compiles under identical strict `-Xlint:all -Werror` and Error Prone + NullAway guarantees.
- Good, because attaching `generated` classes to `main` output publishes them automatically through `:api`'s JAR, `apiElements`, and `runtimeElements` without duplicate JAR entries or extra Gradle module boundaries.
- Good, because future code generation (such as AsyncAPI contract generation) can reuse the exact same source-set boundary.
- Bad, because `:api`'s Gradle build script carries explicit wiring for the `generated` source set and disables `checkstyleGenerated`/`spotbugsGenerated`.
- Follow-up: Verify Gradle configuration-cache reuse on `:api:compileGeneratedJava` and confirm acceptance during review of `harden-java-quality-gates`.
