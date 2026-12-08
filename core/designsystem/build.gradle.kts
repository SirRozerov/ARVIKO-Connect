// Sistema de diseño de ARVIKO Connect: tema, colores, formas, tipografía, iconos y la mascota ARVIKO.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.arviko.connect.core.designsystem"
    compileSdk = 37
    compileSdkMinor = 1
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

composeCompiler { includeComposeMappingFile = false }

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.material3)
}

dependencies {
    testImplementation(libs.junit4)
}

// Las hojas de fotogramas de la mascota se guardan en capturas/ (fuera de Git) para revisarlas a ojo.
tasks.withType<Test>().configureEach {
    systemProperty("capturas.dir", rootProject.layout.projectDirectory.dir("capturas").asFile.absolutePath)
}
