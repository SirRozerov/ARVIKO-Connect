package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.Logro
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Medallas en vector (Roz, 11 dic 2026: las de píxeles «no parecen medallas»). Captura a 360 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h640dp-xxhdpi")
class MedallasTest {
    @get:Rule val regla = createComposeRule()

    private fun captura(modo: ModoTema, nombre: String) {
        val hace = System.currentTimeMillis() - 3 * 24 * 3600_000L
        regla.setContent {
            ConnectTheme(AjustesApariencia(modo = modo)) {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                    FilaLogro(Logro.PRIMERA_CONSULTA, hace)
                    FilaLogro(Logro.PRIMERA_TRANSFERENCIA, hace)
                    FilaLogro(Logro.CURIOSO, null)
                    FilaLogro(Logro.PRECAVIDO, null)
                }
            }
        }
        regla.onNodeWithContentDescription("Primer vistazo, conseguido").assertExists()
        regla.onNodeWithContentDescription("Curioso, por conseguir").assertExists()
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun medallasClaro() = captura(ModoTema.CLARO, "medallas-claro")
    @Test fun medallasOscuro() = captura(ModoTema.OSCURO, "medallas-oscuro")

    @Test fun cadaLogroTieneIcono() { Logro.entries.forEach { iconoLogro(it) } }
}
