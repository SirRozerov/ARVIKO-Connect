package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Cambiar de tema en Ajustes deja la pantalla entera con el tema nuevo, sin restos del viejo (fallo de la 1.3.1). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h640dp-xhdpi")
class CambioTemaTest {
    @get:Rule val regla = createComposeRule()
    private val etiqueta = if (File("src/main/kotlin/org/arviko/connect/ui/ConnectApp.kt").readText().contains("cubierta")) "antes" else "despues"

    private fun luz(c: Int): Double {
        fun canal(v: Int) = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
        return 0.2126 * canal((c shr 16) and 255) + 0.7152 * canal((c shr 8) and 255) + 0.0722 * canal(c and 255)
    }

    private fun comprobar(oscuro: Boolean, paso: String) {
        regla.mainClock.advanceTimeBy(2_000)
        regla.waitForIdle()
        val foto = regla.onRoot().captureToImage().asAndroidBitmap()
        System.getProperty("capturas.dir")?.let { d ->
            val dir = File(d, "1.3.2/tema-" + (etiqueta)).apply { mkdirs() }; File(dir, "$paso.png").outputStream().use { foto.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val fondo = luz(foto.getPixel(foto.width - 3, foto.height * 2 / 5))
        val titulo = regla.onNodeWithText("Apariencia").fetchSemanticsNode().boundsInRoot
        val letras = (titulo.left.toInt() until titulo.right.toInt()).flatMap { x ->
            (titulo.top.toInt() until titulo.bottom.toInt()).map { y -> luz(foto.getPixel(x, y)) } }
        if (oscuro) {
            assertTrue("$paso: fondo claro en tema oscuro ($fondo)", fondo < 0.05)
            assertTrue("$paso: letras sin contraste en oscuro", letras.max() > 0.6)
        } else {
            assertTrue("$paso: fondo oscuro en tema claro ($fondo)", fondo > 0.7)
            assertTrue("$paso: letras sin contraste en claro", letras.min() < 0.08)
        }
    }

    private fun recorrer(telefonoOscuro: Boolean, reducir: Boolean, nombre: String) {
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.SISTEMA, reducirAnimaciones = reducir)) }
        regla.onNodeWithText("Apariencia").performClick()
        comprobar(telefonoOscuro, "$nombre-0-sistema")
        // Recorre los 6 cambios: Sistema→Oscuro→Claro→Sistema→Claro→Oscuro→Sistema.
        listOf(ModoTema.OSCURO, ModoTema.CLARO, ModoTema.SISTEMA, ModoTema.CLARO, ModoTema.OSCURO, ModoTema.SISTEMA).forEachIndexed { i, modo ->
            regla.onNodeWithText(modo.titulo).performScrollTo().performClick()
            val oscuro = when (modo) { ModoTema.OSCURO -> true; ModoTema.CLARO -> false; ModoTema.SISTEMA -> telefonoOscuro }
            comprobar(oscuro, "$nombre-${i + 1}-${modo.name.lowercase()}")
        }
    }

    @Test @Config(qualifiers = "+night") fun telefonoOscuroConAnimaciones() = recorrer(true, false, "noche-anim")
    @Test @Config(qualifiers = "+night") fun telefonoOscuroSinAnimaciones() = recorrer(true, true, "noche-quieto")
    @Test @Config(qualifiers = "+notnight") fun telefonoClaroConAnimaciones() = recorrer(false, false, "dia-anim")
    @Test @Config(qualifiers = "+notnight") fun telefonoClaroSinAnimaciones() = recorrer(false, true, "dia-quieto")

    @Test fun negroPuroYVuelta() {
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.OSCURO)) }
        regla.onNodeWithText("Apariencia").performClick()
        regla.onNodeWithText("Negro puro").performScrollTo().performClick()
        regla.onNodeWithText("Apariencia").performScrollTo()
        comprobar(true, "negro-1")
        regla.onNodeWithText("Claro").performScrollTo().performClick()
        comprobar(false, "negro-2-claro")
        regla.onNodeWithText("Oscuro").performScrollTo().performClick()
        comprobar(true, "negro-3-oscuro")
    }
}
