pluginManagement {
    repositories {
        // google() solo aloja AndroidX y el plugin de Android (AGP), no el Android SDK.
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "arviko-connect"

// Módulos JVM puros (no necesitan el Android SDK).
include(":core:model", ":core:common", ":core:catalog", ":core:parser")
// App Android (Jetpack Compose). Los módulos :core:security, :feature:*… se añadirán después.
// Tema, colores, tipografía y mascota de Connect (Android).
include(":core:designsystem")
include(":app")
