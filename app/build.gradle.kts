import java.util.Properties

// App Android de ARVIKO Connect (Jetpack Compose). Misma base técnica que ARVIKO Shop.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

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
    }

    buildFeatures { compose = true }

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
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
}
