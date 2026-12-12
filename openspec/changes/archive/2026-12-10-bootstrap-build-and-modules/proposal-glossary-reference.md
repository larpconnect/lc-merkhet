# Glossary Reference

| Term | Source Glossary | Context |
| --- | --- | --- |
| Convention Plugin | `glossary/technical.md` | Shared Gradle plugins under `build-logic` applying formatting, static analysis, coverage, and test rules. |
| IOSP-Lite | `glossary/technical.md` | Behavioral isolation constraint referenced in the verification gates introduced by this proposal. |
| Java Platform | `glossary/technical.md` | Module role for `:parent` (external dependency constraints) and `:bom` (local module constraints). |
| Merkhet | `glossary/business.md` | Internal repository and application name being bootstrapped. |
| Module Composition Root | `glossary/technical.md` | Role of `:app` as the sole module assembling sibling Spring configurations. |
| Module Configuration | `glossary/technical.md` | Single public Spring `@Configuration` class exposed per library module. |
| Null-Marked | `glossary/technical.md` | Default non-null contract checked via JSpecify annotations and NullAway. |
| Package-to-Module Parity | `glossary/technical.md` | One top-level Java package per Gradle module under `org.larpconnect.merkhet`. |
| Pure Factory Isolation | `glossary/technical.md` | Behavioral isolation rule isolating `new` object instantiation outside Java `record` types. |
| Version Catalog | `glossary/technical.md` | Centralized `gradle/libs.versions.toml` manifest feeding `build-logic` and `:parent`. |
| Walking Skeleton | `glossary/technical.md` | Initial three-change Milestone 1 slice sequence anchored by this bootstrap change. |
