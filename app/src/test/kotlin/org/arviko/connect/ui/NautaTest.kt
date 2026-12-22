package org.arviko.connect.ui

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h1600dp-xhdpi")
class NautaTest {
    @get:Rule val regla = createAndroidComposeRule<ComponentActivity>()

    private fun segura() = regla.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE

    @Test fun laPantallaDeLaContrasenaNoDejaHacerCapturas() {
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(reducirAnimaciones = true)) }
        assertEquals(0, segura())
        regla.onNode(androidx.compose.ui.test.hasText("Añade tu cuenta Nauta") or androidx.compose.ui.test.hasText("Agregar cuenta")).performClick()
        regla.onNodeWithText("Contraseña (opcional)").assertExists()
        assertEquals(WindowManager.LayoutParams.FLAG_SECURE, segura())
        regla.onNodeWithText("Cancelar").performClick()
        regla.waitForIdle()
        assertEquals(0, segura())
    }

    @Test fun unUsuarioQueNoEsNautaNoSeGuarda() {
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNode(androidx.compose.ui.test.hasText("Añade tu cuenta Nauta") or androidx.compose.ui.test.hasText("Agregar cuenta")).performClick()
        regla.onNodeWithText("Guardar").performClick()
        regla.onNodeWithText("Escribe tu usuario Nauta completo", substring = true).assertExists()
    }

    /** Datos inventados. Con contraseña falsa (bytes cualquiera): solo cuenta que «tiene contraseña». */
    @Test fun eligesLaCuentaYAutenticas() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val dao = org.arviko.connect.datos.BaseConnect.de(app).cuentas()
        kotlinx.coroutines.runBlocking {
            dao.guardar(org.arviko.connect.datos.CuentaNauta("a", "prueba1@nauta.com.cu", "Casa", org.arviko.connect.datos.TipoCuenta.WIFI, ByteArray(12), ByteArray(16)))
            dao.guardar(org.arviko.connect.datos.CuentaNauta("b", "prueba2@nauta.com.cu", "Trabajo", org.arviko.connect.datos.TipoCuenta.WIFI, null, null))
        }
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Casa").fetchSemanticsNodes().isNotEmpty() }
        // La primera queda elegida: «Conectar» listo. Lo avanzado está escondido.
        regla.onNodeWithText("Conectar").assertIsEnabled()
        regla.onNodeWithText("Abrir ventana oficial").assertDoesNotExist()
        // El usuario se ve a medias, nunca entero.
        regla.onNodeWithText("pr•••a1@nauta.com.cu", substring = true).assertExists()
        regla.onNodeWithText("prueba1@nauta.com.cu", substring = true).assertDoesNotExist()
        val dir = java.io.File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        java.io.File(dir, "5-nauta-v2.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        // La de sin contraseña no deja autenticar.
        regla.onNodeWithText("Trabajo").performClick()
        regla.onNodeWithText("Conectar").assertIsNotEnabled()
        // Mantener pulsado: editar o borrar.
        regla.onNodeWithText("Casa").performTouchInput { longClick() }
        regla.onNodeWithText("Editar").assertExists()
        regla.onNodeWithText("Borrar").assertExists()
        kotlinx.coroutines.runBlocking { dao.borrar("a"); dao.borrar("b") }
    }

    /** Sesión abierta (datos inventados): círculo grande con el tiempo y «Cerrar sesión». */
    @Test fun conectadoEnseñaElCirculo() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit()
            .putString("cuenta", "a").putString("alias", "Casa").commit()
        org.arviko.connect.datos.ContadorSesion.iniciar(app, System.currentTimeMillis() - 3_723_000)
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Conectado").fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("Cerrar sesión").assertExists()
        val dir = java.io.File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        java.io.File(dir, "5-nauta-conectado.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        org.arviko.connect.datos.ContadorSesion.terminar(app)
        app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun conectar(restante: Long?) {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit().clear()
            .putString("cuenta", "a").putString("alias", "Casa").commit()
        restante?.let { org.arviko.connect.nauta.SesionNauta.guardarRestante(app, it) }
        org.arviko.connect.datos.ContadorSesion.iniciar(app, System.currentTimeMillis() - 1_520_000)
    }

    private fun limpiar() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        org.arviko.connect.datos.ContadorSesion.terminar(app)
        org.arviko.connect.nauta.AvisoNauta.cancelar(app)
        app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun capturar(nombre: String) {
        val dir = java.io.File(System.getProperty("capturas.dir") ?: "build/capturas", "nauta-premium").apply { mkdirs() }
        java.io.File(dir, "$nombre.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun premium(modo: org.arviko.connect.core.designsystem.ModoTema, restante: Long?, nombre: String) {
        conectar(restante)
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(modo, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Cerrar sesión").fetchSemanticsNodes().isNotEmpty() }
        if (restante != null) {
            regla.onNodeWithText("Tiempo restante").assertExists()
            regla.onNodeWithContentDescription("Tiempo restante no disponible").assertDoesNotExist()
        } else regla.onNodeWithContentDescription("Tiempo restante no disponible").assertExists()
        regla.onNodeWithText("Aviso de tiempo").assertExists()
        capturar(nombre)
    }

    @Test fun premiumConTiempoOscuro() { try { premium(org.arviko.connect.core.designsystem.ModoTema.OSCURO, 4 * 3600 + 1234, "nauta-conectado-oscuro") } finally { limpiar() } }
    @Test fun premiumConTiempoClaro() { try { premium(org.arviko.connect.core.designsystem.ModoTema.CLARO, 4 * 3600 + 1234, "nauta-conectado-claro") } finally { limpiar() } }
    @Test fun premiumSinTiempoOscuro() { try { premium(org.arviko.connect.core.designsystem.ModoTema.OSCURO, null, "nauta-conectado-sin-tiempo-oscuro") } finally { limpiar() } }
    @Test fun premiumSinTiempoClaro() { try { premium(org.arviko.connect.core.designsystem.ModoTema.CLARO, null, "nauta-conectado-sin-tiempo-claro") } finally { limpiar() } }

    /** Hoja «Aviso de tiempo»: programa la alarma y la enseña en el botón. */
    private fun hoja(modo: org.arviko.connect.core.designsystem.ModoTema, n: String) {
        conectar(null)
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(modo, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Aviso de tiempo").fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("Aviso de tiempo").performClick()
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Avisarme en 30 min").fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("15 min").performClick()
        regla.onNodeWithText("Avisarme en 15 min").performClick()
        regla.waitForIdle()
        val a = org.arviko.connect.nauta.AvisoNauta.actual(org.robolectric.RuntimeEnvironment.getApplication())!!
        org.junit.Assert.assertFalse(a.second)
        org.junit.Assert.assertTrue(a.first - System.currentTimeMillis() in 14 * 60_000L..15 * 60_000L)
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Aviso a las", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Captura del contenido de la hoja (la hoja es otra ventana y Robolectric no la fotografía). */
    private fun capturaHoja(modo: org.arviko.connect.core.designsystem.ModoTema, n: String) {
        regla.setContent {
            org.arviko.connect.core.designsystem.ConnectTheme(AjustesApariencia(modo, reducirAnimaciones = true)) {
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    modifier = androidx.compose.ui.Modifier.testTag("hoja")) {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(top = 24.dp)) {
                        ContenidoAvisoTiempo(System.currentTimeMillis() + 900_000L to false, { _, _ -> }, {})
                    }
                }
            }
        }
        regla.onNodeWithText("15 min").performClick()
        regla.waitForIdle()
        val dir = java.io.File(System.getProperty("capturas.dir") ?: "build/capturas", "nauta-premium").apply { mkdirs() }
        java.io.File(dir, "aviso-$n.png").outputStream().use {
            regla.onNode(androidx.compose.ui.test.hasTestTag("hoja")).captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun capturaHojaOscuro() = capturaHoja(org.arviko.connect.core.designsystem.ModoTema.OSCURO, "oscuro")
    @Test fun capturaHojaClaro() = capturaHoja(org.arviko.connect.core.designsystem.ModoTema.CLARO, "claro")

    @Test fun hojaDeAvisoOscuro() { try { hoja(org.arviko.connect.core.designsystem.ModoTema.OSCURO, "oscuro") } finally { limpiar() } }
    @Test fun hojaDeAvisoClaro() { try { hoja(org.arviko.connect.core.designsystem.ModoTema.CLARO, "claro") } finally { limpiar() } }

    /** Notificación fija: con tiempo restante, cuenta atrás y botón «Cerrar sesión». */
    @Test fun notificacionCuentaAtras() {
        try {
            val app = org.robolectric.RuntimeEnvironment.getApplication()
            org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
            conectar(3600)
            val n = org.robolectric.Shadows.shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).allNotifications.single()
            org.junit.Assert.assertTrue(n.extras.getBoolean(androidx.core.app.NotificationCompat.EXTRA_CHRONOMETER_COUNT_DOWN))
            org.junit.Assert.assertTrue(n.`when` > System.currentTimeMillis())
            org.junit.Assert.assertEquals("Cerrar sesión", n.actions.single().title.toString())
        } finally { limpiar() }
    }

    /** Datos inventados: una cuenta Nauta (Wi-Fi ETECSA) y una Nauta Hogar en la misma lista. */
    private fun dosCuentas() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val dao = org.arviko.connect.datos.BaseConnect.de(app).cuentas()
        kotlinx.coroutines.runBlocking {
            dao.guardar(org.arviko.connect.datos.CuentaNauta("a", "prueba1@nauta.com.cu", "Móvil", org.arviko.connect.datos.TipoCuenta.WIFI, ByteArray(12), ByteArray(16)))
            dao.guardar(org.arviko.connect.datos.CuentaNauta("h", "casa.prueba@nauta.com.cu", "Casa", org.arviko.connect.datos.TipoCuenta.HOGAR, ByteArray(12), ByteArray(16)))
        }
    }

    private fun selector(modo: org.arviko.connect.core.designsystem.ModoTema, nombre: String) {
        dosCuentas()
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(modo, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Casa").fetchSemanticsNodes().isNotEmpty() }
        // Una sola pantalla: sin pestañas «Wi-Fi | Hogar»; el tipo sale en cada cuenta.
        regla.onNodeWithText("Hogar").assertDoesNotExist()
        regla.onNode(androidx.compose.ui.test.hasText("Casa") and androidx.compose.ui.test.hasText("Nauta Hogar", substring = true)).assertExists()
        regla.onNode(androidx.compose.ui.test.hasText("Móvil") and androidx.compose.ui.test.hasText("Wi-Fi ETECSA", substring = true)).assertExists()
        capturar(nombre)
    }

    @Test fun unSoloSelectorOscuro() = selector(org.arviko.connect.core.designsystem.ModoTema.OSCURO, "nauta-un-solo-selector-oscuro")
    @Test fun unSoloSelectorClaro() = selector(org.arviko.connect.core.designsystem.ModoTema.CLARO, "nauta-un-solo-selector-claro")

    @Test fun agregarCuentaEligeElTipo() {
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(org.arviko.connect.core.designsystem.ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.onNode(androidx.compose.ui.test.hasText("Añade tu cuenta Nauta") or androidx.compose.ui.test.hasText("Agregar cuenta")).performClick()
        regla.onNodeWithText("Nauta (Wi-Fi ETECSA)").assertExists()
        regla.onNodeWithText("Nauta Hogar").performClick()
        regla.waitForIdle()
        capturar("agregar-cuenta-tipo-oscuro")
        regla.onNodeWithText("Cancelar").performClick()
    }

    @Test fun conectadoHogar() {
        try {
            dosCuentas()
            val app = org.robolectric.RuntimeEnvironment.getApplication()
            app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit().clear()
                .putString("cuenta", "h").putString("alias", "Casa").commit()
            org.arviko.connect.datos.ContadorSesion.iniciar(app, System.currentTimeMillis() - 754_000)
            regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(org.arviko.connect.core.designsystem.ModoTema.OSCURO, reducirAnimaciones = true)) }
            regla.waitUntil(5_000) { regla.onAllNodesWithText("Nauta Hogar").fetchSemanticsNodes().isNotEmpty() }
            regla.onNodeWithText("casa.prueba@nauta.com.cu").assertExists()
            capturar("conectado-hogar-oscuro")
        } finally { limpiar() }
    }
}
