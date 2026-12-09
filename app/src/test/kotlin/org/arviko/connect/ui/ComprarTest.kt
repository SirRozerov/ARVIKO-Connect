package org.arviko.connect.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        regla.onNodeWithText("Contratar").assertDoesNotExist()
        regla.onNodeWithText("Combinado 2 GB").performClick()
        regla.onNodeWithText("Contratar").assertIsDisplayed().performClick()
        regla.onNodeWithText("Abrir *133#").assertIsDisplayed()
        regla.onNodeWithText("ETECSA te pedirá confirmar", substring = true).assertIsDisplayed()
        regla.onNodeWithText("Cancelar").performClick()
        regla.onNodeWithText("Abrir *133#").assertDoesNotExist()
    }

    @Test fun losDatosExtraIndicanSuCanal() {
        regla.setContent { ConnectApp(Pestana.COMPRAR, AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNodeWithText("Extra").performScrollTo().performClick()
        regla.onNodeWithText("Datos Extra 3 GB").performClick()
        regla.onNodeWithText("Contratar").performClick()
        regla.onNodeWithText("no se compra con saldo", substring = true).assertIsDisplayed()
    }
}
