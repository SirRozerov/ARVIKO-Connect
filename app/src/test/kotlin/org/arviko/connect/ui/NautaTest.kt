package org.arviko.connect.ui

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
}
