package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.core.designsystem.TamanoLetra
import org.arviko.connect.widget.textoNautaWidget
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@Config(sdk = [36], qualifiers = "es-w360dp-h1400dp-xhdpi")
class TiempoAroTest {
    @get:Rule val regla = createComposeRule()

    @Test fun formatoDelAro() {
        assertEquals(TiempoAro("0:00:00", null), tiempoAro(0))
        assertEquals(TiempoAro("0:59:00", null), tiempoAro(59 * 60))
        assertEquals(TiempoAro("9:00:00", null), tiempoAro(9 * 3600))
        assertEquals(TiempoAro("99:59:59", null), tiempoAro(99 * 3600 + 59 * 60 + 59))
        assertEquals(TiempoAro("100 h 00 min", "00 s"), tiempoAro(100 * 3600))
        assertEquals(TiempoAro("400 h 00 min", "00 s"), tiempoAro(400 * 3600))
        assertEquals(TiempoAro("440 h 15 min", "21 s"), tiempoAro(440 * 3600 + 15 * 60 + 21))
        assertEquals(TiempoAro("9999 h 59 min", "59 s"), tiempoAro(9999L * 3600 + 59 * 60 + 59))
        assertEquals(TiempoAro("0:00:00", null), tiempoAro(-5))
    }

    @Test fun pastillaQueRepiteElAliasNoSale() {
        assertEquals(listOf("Wi-Fi ETECSA"), pastillasSinRepetir("Nauta Plus", listOf("Wi-Fi ETECSA", "Nauta Plus")))
        assertEquals(listOf("Wi-Fi ETECSA", "Nauta Plus"), pastillasSinRepetir("Casa", listOf("Wi-Fi ETECSA", "Nauta Plus")))
        assertEquals(listOf("Nauta Hogar"), pastillasSinRepetir("Casa", listOf("Nauta Hogar", "nauta hogar")))
    }

    @Test fun etiquetaDelWidget() {
        assertEquals("Nauta conectado · ", textoNautaWidget(null))
        assertEquals("Nauta · te quedan ", textoNautaWidget(99L * 3600))
        assertEquals("Nauta · quedan ", textoNautaWidget(440L * 3600))
    }

    @Test fun aro440hOscuro() = aroCabe(440L * 3600 + 15 * 60 + 21, "440 h 15 min", TamanoLetra.NORMAL, "conectado-400h-oscuro")
    @Test fun aro440hLetraMuyGrande() = aroCabe(440L * 3600 + 15 * 60 + 21, "440 h 15 min", TamanoLetra.MUY_GRANDE, "conectado-400h-letra-grande-oscuro")
    @Test fun aro9999hLetraMuyGrande() = aroCabe(9999L * 3600 + 59 * 60 + 59, "9999 h 59 min", TamanoLetra.MUY_GRANDE, null)
    @Test fun aro99hLetraMuyGrande() = aroCabe(99L * 3600 + 59 * 60 + 59, "99:59:", TamanoLetra.MUY_GRANDE, null)

    private fun aroCabe(restante: Long, texto: String, letra: TamanoLetra, captura: String?) {
        RuntimeEnvironment.setFontScale(if (letra == TamanoLetra.NORMAL) 1f else 1.3f)
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit().clear()
            .putString("cuenta", "a").putString("alias", "Nauta Plus").commit()
        org.arviko.connect.nauta.SesionNauta.guardarRestante(app, restante)
        org.arviko.connect.datos.ContadorSesion.iniciar(app, System.currentTimeMillis() - 1_520_000)
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(ModoTema.OSCURO, reducirAnimaciones = true, tamanoLetra = letra)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Cerrar sesión").fetchSemanticsNodes().isNotEmpty() }
        listOf(texto, "Tiempo restante", "conectado ").forEach { t ->
            val nodo = regla.onNodeWithText(t, substring = true).fetchSemanticsNode()
            val disposicion = mutableListOf<TextLayoutResult>()
            nodo.config[SemanticsActions.GetTextLayoutResult].action?.invoke(disposicion)
            assertFalse("«$t» se sale del aro", disposicion.single().hasVisualOverflow)
            val anchoDp = nodo.boundsInRoot.width / nodo.layoutInfo.density.density
            assert(anchoDp <= 236f * 1.2f * 0.6f + 0.5f) { "«$t» mide $anchoDp dp" }
        }
        captura?.let {
            regla.waitForIdle()
            val dir = File(System.getProperty("capturas.dir") ?: "build/capturas", "nauta-premium").apply { mkdirs() }
            File(dir, "$it.png").outputStream().use { o -> regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, o) }
        }
    }

    @After fun limpiar() {
        val app = RuntimeEnvironment.getApplication()
        org.arviko.connect.datos.ContadorSesion.terminar(app)
        app.getSharedPreferences("sesion_nauta_directa", android.content.Context.MODE_PRIVATE).edit().clear().commit()
    }
}
