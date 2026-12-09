package org.arviko.connect.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** «Contratar» nunca compra directamente: sin código comprobado lleva al menú *133# con su aviso. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h880dp-xhdpi")
class ComprarTest {
    @get:Rule val regla = createComposeRule()

    @Test fun elegirYContratarAbreElMenuOficialConConfirmacion() {
        regla.setContent { ConnectApp(Pestana.COMPRAR, AjustesApariencia(reducirAnimaciones = true)) }
        // Una tarjeta por grupo: el botón está apagado hasta elegir un paquete.
        regla.onAllNodesWithContentDescription("Comprar: elige un paquete primero")[0].assertIsNotEnabled()
        regla.onNodeWithText("Combinado 2 GB").performClick()
        val dir = java.io.File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        java.io.File(dir, "2-comprar-elegido.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        regla.onNodeWithContentDescription("Comprar Combinado 2 GB por 120 CUP").performClick()
        regla.onNodeWithText("¿Comprar Combinado 2 GB por 120 CUP con la SIM 1?").assertIsDisplayed()
        regla.onNodeWithText("Escribe 1 y pulsa Enviar", substring = true).assertIsDisplayed()
        regla.onNodeWithText("La primera vez", substring = true).assertDoesNotExist()  // ya probado en un móvil
        java.io.File(dir, "comprar-un-toque.png").outputStream().use {
            regla.onNode(androidx.compose.ui.test.isDialog()).captureToImage().asAndroidBitmap()
                .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        regla.onNodeWithText("Cancelar").performClick()
        regla.onNodeWithText("¿Comprar Combinado 2 GB", substring = true).assertDoesNotExist()
    }

    @Test fun soloLoQueSeCompraConSaldo() {
        regla.setContent { ConnectApp(Pestana.COMPRAR, AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNodeWithText("Nauta Hogar 30 h").assertDoesNotExist()
        regla.onNodeWithText("Datos Extra 3 GB").assertDoesNotExist()
        regla.onNodeWithText("Habilitar tarifa por consumo").assertDoesNotExist()
        regla.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
            .performScrollToNode(androidx.compose.ui.test.hasText("se compran en Transfermóvil", substring = true))
        regla.onNodeWithText("se compran en Transfermóvil", substring = true).assertIsDisplayed()
    }
}
