import java.util.Properties

// App Android de ARVIKO Connect (Jetpack Compose). Misma base técnica que ARVIKO Shop.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Esquemas de la base de datos en el repositorio: sirven para revisar y probar las migraciones.
room { schemaDirectory("$projectDir/schemas") }

android {
    namespace = "org.arviko.connect"
    // Compose (BOM 2026.12) exige compilar contra Android 17 (API 37.1), igual que en ARVIKO Shop.
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "org.arviko.connect"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        // Único sitio donde se cambia de dónde se lee la versión publicada (web de ARVIKO).
        buildConfigField("String", "URL_VERSION", "\"https://arviko-app.github.io/connect/version.json\"")
    }

    buildFeatures { compose = true; buildConfig = true }

    // Robolectric necesita los recursos de la app para las pruebas de pantallas.
    testOptions { unitTests.isIncludeAndroidResources = true }

    // Firma propia de Connect (mismo método que Shop, llave distinta): la llave y sus contraseñas están
    // fuera del repositorio, en ~/.config/arviko/connect-firma.properties (solo legible por su dueña).
    // Si no existe, el release se firma con la llave de depuración (solo para pruebas).
    val firma = Properties().apply {
        val archivo = File(System.getProperty("user.home"), ".config/arviko/connect-firma.properties")
        providers.fileContents(objects.fileProperty().fileValue(archivo)).asText.orNull?.let { load(it.reader()) }
    }
    signingConfigs {
        if (!firma.isEmpty) create("connect") {
            storeFile = File(firma.getProperty("storeFile"))
            storePassword = firma.getProperty("storePassword")
            keyAlias = firma.getProperty("keyAlias")
            keyPassword = firma.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (!firma.isEmpty) signingConfigs.getByName("connect") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

// El archivo de correspondencias de Compose necesitaría otra herramienta; no hace falta.
composeCompiler { includeComposeMappingFile = false }

dependencies {
    implementation(project(":core:catalog"))
    implementation(project(":core:parser"))
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.room.runtime)
    implementation(libs.biometric)
    implementation(libs.work.runtime)
    ksp(libs.room.compiler)

    // Pruebas de pantallas y capturas en la computadora con Robolectric (sin teléfono ni emulador).
    // No van en el APK de publicación.
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

/*
 * Robolectric con Android 16 (SDK 36) necesita Java 21 para las pruebas (igual que en Shop).
 * Se usa el Java 21 del sistema si existe; la compilación sigue con el JDK 17.
 * Las capturas de pantalla se guardan en capturas/ (fuera del repositorio, ver .gitignore).
 */
val java21 = File("/usr/lib/jvm/java-21-openjdk-amd64/bin/java")
tasks.withType<Test>().configureEach {
    if (java21.exists()) executable = java21.path
    systemProperty("capturas.dir", rootProject.file("capturas").absolutePath)
    maxHeapSize = "1g"
}
