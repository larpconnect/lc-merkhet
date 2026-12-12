# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Convention Plugin | `glossary/technical.md` | Precompiled Kotlin DSL plugins in `build-logic` applied to platform, Java, Spring, and integration modules. |
| IOSP-Lite | `glossary/technical.md` | Behavioral isolation constraint whose mechanical vs. review-backed enforcement boundary is defined here. |
| Java Platform | `glossary/technical.md` | Gradle `java-platform` role used for `:parent` and `:bom`. |
| LarpSync | `glossary/business.md` | External published name referenced once in the design context header. |
| Merkhet | `glossary/business.md` | Internal application and build-workspace name across narrative and C4 diagrams. |
| Module Composition Root | `glossary/technical.md` | Role of `:app` in C4 Level 3 and Decision 4 as sole assembler of sibling Spring configurations. |
| Module Configuration | `glossary/technical.md` | Single public Spring `@Configuration` class declared per library module. |
| Null-Marked | `glossary/technical.md` | JSpecify `@NullMarked` package contract enforced at compile time via NullAway. |
| Package-to-Module Parity | `glossary/technical.md` | Structural invariant restricting each Java module to `org.larpconnect.merkhet.<module>`. |
| Pure Factory Isolation | `glossary/technical.md` | Conservative ArchUnit bytecode rule separating `new` instantiation from collaborator invocations. |
| Version Catalog | `glossary/technical.md` | Single `gradle/libs.versions.toml` manifest shared by `build-logic` and `:parent`. |
| Walking Skeleton | `glossary/technical.md` | Three-change Milestone 1 slice sequence contextualizing this design. |
