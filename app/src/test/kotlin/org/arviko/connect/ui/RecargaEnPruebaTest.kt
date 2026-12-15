package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h1100dp-xhdpi")
class RecargaEnPruebaTest {
    @get:Rule val regla = createComposeRule()

    @Test fun recargarConTarjetaDiceQueEstaEnPrueba() {
        regla.setContent { ConnectApp(primerArranque = false, aparienciaInicial = AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNode(hasText("Con el código de la tarjeta") and hasClickAction(), useUnmergedTree = false).performScrollTo().performClick()
        regla.waitForIdle()
        regla.onNodeWithText("En prueba").assertExists()
        regla.onNodeWithText("Aún no se ha comprobado", substring = true).assertExists()
        File(File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }, "recargar-en-prueba.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
