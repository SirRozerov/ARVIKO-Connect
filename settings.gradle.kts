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

rootProject.name = "arviko-connect"

// Módulos JVM puros (no necesitan el Android SDK).
include(":core:model", ":core:common", ":core:catalog", ":core:parser")
// Los módulos Android (:app, :core:security, :feature:*…) se añadirán cuando haya SDK.
