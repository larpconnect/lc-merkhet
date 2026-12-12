# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Contract-First API | `glossary/technical.md` | OpenAPI-generated sources compiled in an isolated `:api` source set without `-Werror`. |
| Convention Plugin | `glossary/technical.md` | Shared `build-logic` plugins applying `javac` linting, formatting, analysis, testing, and coverage enforcement. |
| Module Composition Root | `glossary/technical.md` | Role of `:app` as the only production module allowed to import sibling Spring configurations. |
| Module Configuration | `glossary/technical.md` | Single public Spring `@Configuration` class allowed per library module, replacing `@Singleton` annotations. |
| Null-Marked | `glossary/technical.md` | Package-level `@NullMarked` contract enforced across handwritten code by JSpecify, NullAway, and Error Prone nullness checks. |
| Package-to-Module Parity | `glossary/technical.md` | Structural requirement restricting each module to `org.larpconnect.merkhet.<module>`. |
| Pure Factory Isolation | `glossary/technical.md` | Conservative ArchUnit bytecode guard preventing `new` instantiation from mixing with unrelated calls. |
