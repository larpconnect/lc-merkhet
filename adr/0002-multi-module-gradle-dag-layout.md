# ADR-0002: Adopt a Twelve-Module Acyclic Gradle Layout with Package-to-Module Parity

- Status: Accepted
- Date: 2026-12-10

## Context and Problem Statement

Repository planning documents gave conflicting module counts: `DESIGN.md` mentioned a six-module Gradle build without enumerating it, `openspec/config.yaml` listed eleven modules (`build-logic`, `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:frontend`), and `AGENTS.md` additionally designated `:integration` for integration and end-to-end tests while requiring **Package-to-Module Parity**. We need one authoritative module layout before writing build or application code.

## Considered Options

- Standardize all twelve modules (`build-logic`, `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, `:frontend`) up front with one top-level package `org.larpconnect.merkhet.<module>` per Java module
- Scaffold only the subset actively used by the **Walking Skeleton** and defer `:domain` and `:messaging` until later milestones
- Place integration tests inside `:app` instead of maintaining a dedicated `:integration` module

## Decision Outcome

Chosen option: "Standardize all twelve modules (`build-logic`, `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, `:frontend`) up front with one top-level package `org.larpconnect.merkhet.<module>` per Java module", because it unifies `openspec/config.yaml` with `AGENTS.md`, isolates slow integration and Cucumber tests inside `:integration`, and freezes module boundaries before parallel feature work begins.

### Consequences

- Good, because downstream Milestone 1–3 changes drop directly into existing modules without modifying `settings.gradle.kts`, `:bom`, or root ArchUnit topology.
- Good, because strict **Package-to-Module Parity** (`org.larpconnect.merkhet.<module>`) eliminates split packages and simplifies cyclic-dependency checks.
- Bad, because `:domain` and `:messaging` begin as empty placeholder modules with minor scaffolding overhead during bootstrap.
- Follow-up: Update the outdated six-module count in `DESIGN.md` to match the twelve-module layout.
