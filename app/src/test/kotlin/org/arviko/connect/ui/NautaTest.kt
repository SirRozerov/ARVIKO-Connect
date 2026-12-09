package org.arviko.connect.ui

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.junit.Assert.assertEquals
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
        regla.onNodeWithText("Añadir cuenta").performClick()
        regla.onNodeWithText("Contraseña (opcional)").assertExists()
        assertEquals(WindowManager.LayoutParams.FLAG_SECURE, segura())
        regla.onNodeWithText("Cancelar").performClick()
        regla.waitForIdle()
        assertEquals(0, segura())
    }

    @Test fun unUsuarioQueNoEsNautaNoSeGuarda() {
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNodeWithText("Añadir cuenta").performClick()
        regla.onNodeWithText("Guardar").performClick()
        regla.onNodeWithText("Escribe un usuario Nauta completo", substring = true).assertExists()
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
        // La primera queda elegida: «Autenticar» listo. Lo avanzado está escondido.
        regla.onNodeWithText("Autenticar").assertIsEnabled()
        regla.onNodeWithText("Abrir ventana oficial").assertDoesNotExist()
        // La de sin contraseña no deja autenticar.
        regla.onNodeWithText("Trabajo").performClick()
        regla.onNodeWithText("Autenticar").assertIsNotEnabled()
        // Mantener pulsado: editar o borrar.
        regla.onNodeWithText("Casa").performTouchInput { longClick() }
        regla.onNodeWithText("Editar").assertExists()
        regla.onNodeWithText("Borrar").assertExists()
        kotlinx.coroutines.runBlocking { dao.borrar("a"); dao.borrar("b") }
    }
}
