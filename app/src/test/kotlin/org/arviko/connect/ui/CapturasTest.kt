package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Comprueba que las pantallas de ejemplo se dibujan y guarda sus capturas PNG (oscuro y claro) en
 * capturas/, sin emulador. Las animaciones van quitadas para que la captura sea siempre igual.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h880dp-xhdpi")
class CapturasTest {
    @get:Rule val regla = createComposeRule()

    private fun capturar(nombre: String, pestana: Pestana, modo: ModoTema, textoEsperado: String, letraGrande: Boolean = false) {
        regla.setContent { ConnectApp(pestana, AjustesApariencia(modo = modo, reducirAnimaciones = true, tamanoLetra = if (letraGrande) org.arviko.connect.core.designsystem.TamanoLetra.GRANDE else org.arviko.connect.core.designsystem.TamanoLetra.NORMAL)) }
        regla.waitForIdle()
        regla.onNodeWithText(textoEsperado, substring = true).assertExists()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "$nombre-${modo.name.lowercase()}${if (letraGrande) "-letra-grande" else ""}.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test @Config(qualifiers = "+h1750dp") fun inicioOscuro() = capturar("1-inicio", Pestana.INICIO, ModoTema.OSCURO, "Saldo principal")
    @Test @Config(qualifiers = "+h1750dp") fun inicioClaro() = capturar("1-inicio", Pestana.INICIO, ModoTema.CLARO, "Saldo principal")
    @Test @Config(qualifiers = "+h1500dp") fun nautaOscuro() = capturar("5-nauta", Pestana.NAUTA, ModoTema.OSCURO, "Añade tu cuenta Nauta")
    @Test @Config(qualifiers = "+h1500dp") fun nautaClaro() = capturar("5-nauta", Pestana.NAUTA, ModoTema.CLARO, "Añade tu cuenta Nauta")
    @Test @Config(qualifiers = "+h6000dp") fun comprarOscuro() = capturar("2-comprar", Pestana.COMPRAR, ModoTema.OSCURO, "Precios revisados el 09-12-2026")
    @Test @Config(qualifiers = "+h6000dp") fun comprarClaro() = capturar("2-comprar", Pestana.COMPRAR, ModoTema.CLARO, "Precios revisados el 09-12-2026")
    @Test @Config(qualifiers = "+h3600dp") fun ajustesOscuro() = capturar("3-ajustes", Pestana.MAS, ModoTema.OSCURO, "no es una app oficial de ETECSA")
    @Test @Config(qualifiers = "+h3600dp") fun ajustesClaro() = capturar("3-ajustes", Pestana.MAS, ModoTema.CLARO, "no es una app oficial de ETECSA")
    // Letra grande con la letra de Android al 130 %: nada debe cortarse.
    @Test @Config(qualifiers = "+h2600dp", fontScale = 1.3f) fun inicioLetraGrande() =
        capturar("1-inicio", Pestana.INICIO, ModoTema.OSCURO, "Saldo principal", letraGrande = true)
    @Test @Config(qualifiers = "+h8000dp", fontScale = 1.3f) fun comprarLetraGrande() =
        capturar("2-comprar", Pestana.COMPRAR, ModoTema.CLARO, "Precios revisados el", letraGrande = true)
    @Test @Config(qualifiers = "+h3600dp") fun ajustesNegroPuro() {
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true, negroPuro = true)) }
        regla.onNodeWithText("Apariencia").performClick()
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "3-ajustes-negro-puro.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test @Config(qualifiers = "+h3600dp") fun ajustesSeguridad() {
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.onNodeWithText("Seguridad y privacidad").performClick()
        regla.onNodeWithText("Bloquear con PIN").assertExists()
        regla.onNodeWithContentDescription("Volver").performClick()
        regla.onNodeWithText("Buscar actualizaciones", substring = true).assertExists()
        regla.onNodeWithText("Síguenos").assertExists()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "3-ajustes-seguridad.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
