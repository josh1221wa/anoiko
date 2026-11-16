rootProject.name = "anoiko"

pluginManagement {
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
    }
}

// Shared Kotlin Multiplatform code
include(":shared:core") // rules, event log, derivation, backup format (no UI)
include(":shared:ui")   // Compose Multiplatform UI: theme, wall, screens

// Platform apps
include(":apps:android")
