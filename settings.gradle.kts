pluginManagement {
    // convention plugins: canze.android.application, canze.android.compose, ... (build-logic/README.md)
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "CanZE"
include(":app")
// generates the baseline and startup profiles of :app and measures its startup (canze.android.benchmark)
include(":benchmarks")
