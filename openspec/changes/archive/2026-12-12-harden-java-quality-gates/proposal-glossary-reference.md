# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Contract-First API | `glossary/technical.md` | OpenAPI-generated server interfaces and models in `:api` isolated from handwritten `-Werror` compilation. |
| Convention Plugin | `glossary/technical.md` | Shared `build-logic` plugin (`merkhet.java-conventions`) enforcing all six Java quality gates by default. |
| Module Configuration | `glossary/technical.md` | Explicit Spring `@Configuration` class where bean scoping replaces forbidden `@Singleton` type annotations. |
| Null-Marked | `glossary/technical.md` | Package-level `@NullMarked` contract reinforced by NullAway and Error Prone nullness error checks. |
| Version Catalog | `glossary/technical.md` | Centralized `gradle/libs.versions.toml` retaining the latest pinned versions of all quality tools. |
