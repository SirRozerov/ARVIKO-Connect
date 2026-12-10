package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.core.designsystem.TamanoLetra
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.TipoCuenta
import org.arviko.connect.nauta.SesionNauta
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Revisión visual: cada pantalla en 360 dp, en claro con letra normal y en negro con la letra más grande. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h1800dp-xhdpi", fontScale = 1.3f)
class RevisionPantallasTest {
    @get:Rule val regla = createComposeRule()

    private val variantes = listOf(
        "claro" to AjustesApariencia(modo = ModoTema.CLARO, reducirAnimaciones = true),
        "negro-letra-max" to AjustesApariencia(modo = ModoTema.OSCURO, negroPuro = true, reducirAnimaciones = true, tamanoLetra = TamanoLetra.MUY_GRANDE),
    )

    private fun guardar(nombre: String) {
        regla.waitForIdle()
        val dir = File("build/revision").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pestana(p: Pestana, v: Int) {
        val (nombre, apariencia) = variantes[v]
        regla.setContent { ConnectApp(p, apariencia) }
        guardar("${p.name.lowercase()}-$nombre")
    }

    private fun menu(seccion: String, v: Int) {
        val (nombre, apariencia) = variantes[v]
        regla.setContent { ConnectApp(Pestana.INICIO, apariencia) }
        regla.onNodeWithContentDescription("Abrir menú").performClick()
        regla.onNodeWithText(seccion).performClick()
        guardar("${seccion.lowercase()}-$nombre")
    }

    private fun conSesionNauta() {
        val c = RuntimeEnvironment.getApplication()
        SesionNauta.guardar(c, CuentaNauta("a", "prueba1@nauta.com.cu", "Móvil", TipoCuenta.WIFI, null, null), null)
        SesionNauta.guardarRestante(c, 440L * 3600 + 15 * 60 + 21)
        ContadorSesion.iniciar(c, titulo = "Conectado con Móvil")
    }

    @Test fun inicio0() = pestana(Pestana.INICIO, 0)
    @Test fun inicio1() = pestana(Pestana.INICIO, 1)
    @Test fun comprar0() = pestana(Pestana.COMPRAR, 0)
    @Test fun comprar1() = pestana(Pestana.COMPRAR, 1)
    @Test fun nauta0() = pestana(Pestana.NAUTA, 0)
    @Test fun nauta1() = pestana(Pestana.NAUTA, 1)
    @Test fun nautaSesion0() { conSesionNauta(); pestana(Pestana.NAUTA, 0).also { renombrar("nauta-claro", "nauta-sesion-claro") } }
    @Test fun nautaSesion1() { conSesionNauta(); pestana(Pestana.NAUTA, 1).also { renombrar("nauta-negro-letra-max", "nauta-sesion-negro-letra-max") } }
    @Test fun mas0() = pestana(Pestana.MAS, 0)
    @Test fun mas1() = pestana(Pestana.MAS, 1)
    @Test fun red0() = menu("Red", 0)
    @Test fun red1() = menu("Red", 1)
    @Test fun servicios0() = menu("Servicios", 0)
    @Test fun servicios1() = menu("Servicios", 1)

    private fun renombrar(de: String, a: String) { File("build/revision/$de.png").renameTo(File("build/revision/$a.png")) }
}
