import java.security.KeyStore
import java.security.MessageDigest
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

fun numeroDeCommits(): Int = runCatching {
    providers.exec { commandLine("git", "rev-list", "--count", "HEAD"); isIgnoreExitValue = true }
        .standardOutput.asText.get().trim().toInt()
}.getOrDefault(1).coerceAtLeast(1)

// +1: la 0.5.0 corregida para testers se entregó sin commit nuevo (Roz, 11 dic 2026) con el número 101.
// +3: la 1.3.1, la 1.3.2 y la 1.3.3 se entregaron (17 dic 2026) encima de la 1.3.0, sin commit entre medias. Nunca bajar este extra.
// +1 más: la 1.3.4 (pantallas pequeñas, 17 dic 2026), también sin commit.
// +1 más: la 1.4.0 (18 dic 2026), también sin commit.
val EXTRA_VERSION_CODE = 13
fun codigoVersion() = numeroDeCommits() + EXTRA_VERSION_CODE

// Un APK de entrega sin la llave oficial de Connect no se puede instalar encima del anterior: se para aquí.
// Y su versionCode tiene que ser MAYOR que el último entregado (app/ultimo-version-code-entregado.txt):
// si no, Android no deja actualizar. Ver docs/LANZAMIENTO.md.
val HUELLA_OFICIAL = "753628ea8956da656961ce427a68fadd5d3191340b7c534f37526ba4e6c2ffa5"
tasks.matching { it.name == "packageRelease" || it.name == "assembleRelease" }.configureEach {
    doFirst {
        val f = File(System.getProperty("user.home"), ".config/arviko/connect-firma.properties")
        if (!f.exists()) throw GradleException("Falta la llave de firma de Connect (~/.config/arviko/connect-firma.properties). Sin ella no se genera el APK de entrega.")
        val p = Properties().apply { f.reader().use { load(it) } }
        val ks = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            File(p.getProperty("storeFile")).inputStream().use { load(it, p.getProperty("storePassword").toCharArray()) }
        }
        val huella = MessageDigest.getInstance("SHA-256").digest(ks.getCertificate(p.getProperty("keyAlias")).encoded)
            .joinToString("") { "%02x".format(it) }
        if (huella != HUELLA_OFICIAL) throw GradleException("La llave no es la oficial de ARVIKO Connect (huella $huella).")
        val ultimo = file("ultimo-version-code-entregado.txt").readText().trim().toInt()
        val actual = codigoVersion()
        if (actual <= ultimo) throw GradleException("versionCode $actual no es mayor que el último entregado ($ultimo). Genera desde main actualizada.")
    }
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
        // Sube solo en cada commit (número de commits de la rama): una entrega nueva siempre tiene un
        // versionCode mayor y Android la instala ENCIMA, sin borrar datos. Sin git (raro), 1.
        versionCode = codigoVersion()
        versionName = "1.6.1"
        // Único sitio donde se cambia de dónde se lee la versión publicada (web de ARVIKO).
        buildConfigField("String", "URL_VERSION", "\"https://arviko-app.github.io/connect/version.json\"")
    }

    buildFeatures { compose = true; buildConfig = true }

    // Robolectric necesita los recursos de la app para las pruebas de pantallas.
    testOptions { unitTests.isIncludeAndroidResources = true }

    // Firma propia de Connect (mismo método que Shop, llave distinta): la llave y sus contraseñas están
    // fuera del repositorio, en ~/.config/arviko/connect-firma.properties (solo legible por su dueña).
    // Si no existe, el release NO se genera: con otra llave Android no dejaría actualizar encima y la
    // persona tendría que desinstalar (y perdería sus cuentas Nauta).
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
            signingConfig = if (!firma.isEmpty) signingConfigs.getByName("connect") else null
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
