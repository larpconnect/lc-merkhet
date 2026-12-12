# ADR-0003: Centralize Dependency Versions in a Single Version Catalog Feeding build-logic and Java Platforms

- Status: Accepted
- Date: 2026-12-10

## Context and Problem Statement

Existing project documentation named three version-management mechanisms: a `libs.versions.toml` file in `DESIGN.md`, a centralized registry inside `build-logic` in `AGENTS.md`, and `:parent` and `:bom` **Java Platform** modules in `openspec/config.yaml`. Maintaining independent version declarations across those layers would guarantee drift during upgrades.

## Considered Options

- Use `gradle/libs.versions.toml` as the single **Version Catalog**, imported by `build-logic` and exported through `:parent` (`java-platform`), while `:bom` (`java-platform`) constrains all local Java modules
- Define versions as Kotlin constants inside `build-logic` and omit `gradle/libs.versions.toml`
- Let each subproject declare library versions directly without `:parent` or `:bom`

## Decision Outcome

Chosen option: "Use `gradle/libs.versions.toml` as the single **Version Catalog**, imported by `build-logic` and exported through `:parent` (`java-platform`), while `:bom` (`java-platform`) constrains all local Java modules", because every third-party version lives in exactly one standard Gradle location while still honoring the `build-logic`, `:parent`, and `:bom` architecture.

### Consequences

- Good, because upgrading any third-party library or plugin edits a single entry in `gradle/libs.versions.toml` and works natively with automated dependency-update tooling.
- Good, because `:parent` aligns transitive versions across all Java subprojects via imported Spring Boot and JUnit BOMs, and `:bom` provides one constraint artifact covering `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, and `:test`.
- Bad, because adding a new dependency requires updating both the **Version Catalog** (and `:parent` if constrained globally) before referencing it in a subproject.
- Follow-up: Align the version-registry phrasing in `AGENTS.md` to reference `gradle/libs.versions.toml` feeding `build-logic` and `:parent`.
