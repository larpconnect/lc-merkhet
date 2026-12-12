# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Convention Plugin | `glossary/technical.md` | Shared `build-logic` plugins applying formatting, analysis, testing, and coverage enforcement. |
| Module Composition Root | `glossary/technical.md` | Role of `:app` as the only production module allowed to import sibling Spring configurations. |
| Module Configuration | `glossary/technical.md` | Single public Spring `@Configuration` class allowed per library module. |
| Null-Marked | `glossary/technical.md` | Package-level `@NullMarked` contract enforced across handwritten code by JSpecify and NullAway. |
| Package-to-Module Parity | `glossary/technical.md` | Structural requirement restricting each module to `org.larpconnect.merkhet.<module>`. |
| Pure Factory Isolation | `glossary/technical.md` | Conservative ArchUnit bytecode guard preventing `new` instantiation from mixing with unrelated calls. |
