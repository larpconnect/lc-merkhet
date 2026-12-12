# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Contract-First API | `glossary/technical.md` | OpenAPI-generated sources compiled in an isolated `:api` source set without `-Werror`. |
| Convention Plugin | `glossary/technical.md` | Shared `build-logic` plugin enforcing `javac` linting, Spotless, Checkstyle, Error Prone, SpotBugs, and JaCoCo. |
| Module Configuration | `glossary/technical.md` | Explicit Spring `@Configuration` class replacing `@Singleton` annotations and handled cleanly in JaCoCo checks. |
| Null-Marked | `glossary/technical.md` | Package-level `@NullMarked` contract guarded by NullAway and Error Prone nullness errors. |
