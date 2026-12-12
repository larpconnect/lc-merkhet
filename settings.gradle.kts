rootProject.name = "lc-merkhet"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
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
