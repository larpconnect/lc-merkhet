# ADR-0001: Use Spring Boot 4 with One Explicit Module Configuration per Library Module

- Status: Accepted
- Date: 2026-12-10

## Context and Problem Statement

`DESIGN.md` targets Spring Boot 4.x for **Merkhet**, whereas legacy lines in `AGENTS.md` required one public Guice module per package layer with composition limited to the application entry-point module (alongside retired Apache Pekko and HornetQ references). We need a single, idiomatic Spring dependency-injection composition rule that prevents hidden cross-module bean wiring.

## Considered Options

- One explicit public Spring `@Configuration` **Module Configuration** class per library module, imported strictly by `:app` (the **Module Composition Root**)
- Broad Spring Boot component scanning across `org.larpconnect.merkhet`
- One explicit public Spring `@Configuration` class per package layer chaining `@Import` downward
- Retaining Google Guice alongside Spring Boot 4

## Decision Outcome

Chosen option: "One explicit public Spring `@Configuration` **Module Configuration** class per library module, imported strictly by `:app` (the **Module Composition Root**)", because it preserves explicit, inspectable root composition while staying native to Spring Boot 4 without dual-container or per-package boilerplate.

### Consequences

- Good, because the complete production Spring wiring graph is visible directly from `:app` with zero accidental cross-module component discovery.
- Good, because library modules stay isolated and easy to assemble selectively in tests.
- Good, because retiring legacy Guice, Apache Pekko, and HornetQ removes conflicting runtime requirements.
- Bad, because adding a new library bean or module requires explicitly registering it inside that module's **Module Configuration** (and importing any new module inside `:app`).
- Follow-up: Enforce configuration count, prohibition on cross-module `@Import` in library production code, and prohibition on unrestricted scanning via ArchUnit; remove the legacy references from `AGENTS.md`.
