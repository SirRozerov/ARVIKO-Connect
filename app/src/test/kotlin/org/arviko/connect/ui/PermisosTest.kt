package org.arviko.connect.ui

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h1100dp-xhdpi")
class PermisosTest {
    @get:Rule val regla = createComposeRule()

    private fun abrir() = regla.setContent {
        ConnectApp(aparienciaInicial = AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true), primerArranque = true)
    }

    @Test fun soloLosPermisosQueSeUsan() {
        assertEquals(listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE, Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.ACCESS_FINE_LOCATION), permisosApp(36).map { it.permiso })
        // Antes de Android 13 las notificaciones no se piden.
        assertEquals(3, permisosApp(32).size)
        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            permisosApp(36).last().pedidos)
    }

    @Test fun primerArranqueEnsenaLaListaYSeGuarda() {
        abrir()
        regla.onNodeWithText("Paso 1 de 3").assertExists()
        File(File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }, "6-bienvenida-oscuro.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        regla.onNodeWithText("Empezar").performScrollTo().performClick()
        regla.onNodeWithText("Permisos de ARVIKO Connect").assertExists()
        regla.onNodeWithText("Teléfono").assertIsOn()
        regla.onNodeWithText("Ubicación").performScrollTo().assertIsOn()
        regla.onNodeWithText("Notificaciones").performClick()
        regla.onNodeWithText("Notificaciones").assertIsOff()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "7-permisos-oscuro.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        regla.onNodeWithText("Ahora no").performScrollTo().performClick()
        regla.onNodeWithText("¡Todo listo!").assertExists()
        regla.onNodeWithText("Ir a Inicio").performScrollTo().performClick()
        regla.waitForIdle()
        regla.onNodeWithText("Saldo principal").assertExists()
        assertTrue(PrimerArranque.hecho(RuntimeEnvironment.getApplication()))
    }

    @Test fun permitirTodosPideLosPermisosAAndroid() {
        abrir()
        regla.onNodeWithText("Empezar").performScrollTo().performClick()
        regla.onNodeWithText("Permitir todos").performScrollTo().performClick()
        regla.waitForIdle()
        // En la prueba Android no contesta al diálogo: la pantalla espera su respuesta.
        regla.onNodeWithText("Permisos de ARVIKO Connect").assertExists()
    }

    @Test fun laBienvenidaSePuedeSaltar() {
        regla.setContent { ConnectApp(primerArranque = true, aparienciaInicial = AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNodeWithText("Saltar").performClick()
        regla.waitForIdle()
        regla.onNodeWithText("Saldo principal").assertExists()
        assertTrue(PrimerArranque.hecho(RuntimeEnvironment.getApplication()))
    }
}
