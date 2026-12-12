rootProject.name = "lc-merkhet"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

includeBuild("build-logic")

include(
    ":parent",
    ":bom",
    ":api",
    ":common",
    ":domain",
    ":persistence",
    ":messaging",
    ":app",
    ":test",
    ":integration",
    ":frontend",
)
