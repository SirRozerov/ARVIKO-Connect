package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h880dp-xhdpi")
class CapturasNegroPuroTest {
    @get:Rule val regla = createComposeRule()

    private fun capturar(nombre: String, pestana: Pestana, textoEsperado: String) {
        regla.setContent { ConnectApp(pestana, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true, negroPuro = true)) }
        regla.waitForIdle()
        regla.onNodeWithText(textoEsperado, substring = true).assertExists()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "$nombre-negro-puro.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test @Config(qualifiers = "+h1750dp") fun inicio() = capturar("1-inicio", Pestana.INICIO, "Saldo principal")
    @Test @Config(qualifiers = "+h3000dp") fun comprar() = capturar("2-comprar", Pestana.COMPRAR, "revisados el")
    @Test @Config(qualifiers = "+h1500dp") fun nauta() = capturar("5-nauta", Pestana.NAUTA, "Añade tu cuenta Nauta")

    @Test fun soloEnOscuro() {
        val vistos = mutableListOf<Boolean>()
        regla.setContent {
            org.arviko.connect.core.designsystem.ConnectTheme(AjustesApariencia(modo = ModoTema.CLARO, negroPuro = true)) {
                vistos += org.arviko.connect.core.designsystem.esNegroPuro() }
            org.arviko.connect.core.designsystem.ConnectTheme(AjustesApariencia(modo = ModoTema.OSCURO, negroPuro = true)) {
                vistos += org.arviko.connect.core.designsystem.esNegroPuro() }
        }
        regla.waitForIdle()
        org.junit.Assert.assertEquals(listOf(false, true), vistos.take(2))
    }
}
