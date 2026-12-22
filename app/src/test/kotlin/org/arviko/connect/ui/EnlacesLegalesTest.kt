package org.arviko.connect.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.arviko.connect.core.designsystem.AjustesApariencia
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h3000dp-xhdpi")
class EnlacesLegalesTest {
    @get:Rule val regla = createComposeRule()

    private fun buscar(texto: String) {
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(reducirAnimaciones = true)) }
        regla.onNodeWithContentDescription("Buscar un ajuste").performClick()
        regla.onNodeWithText("Buscar un ajuste", substring = true).performTextInput(texto)
        regla.waitForIdle()
    }

    @Test fun buscarTerminosLlevaAAcercaDe() {
        buscar("términos")
        regla.onAllNodesWithText("Acerca de").onFirst().assertExists()
        regla.onNodeWithText("Términos").performScrollTo().assertExists()
        regla.onNodeWithText("Privacidad").performScrollTo().assertExists()
    }

    @Test fun buscarPrivacidadTambienMuestraLosBotones() {
        buscar("privacidad")
        regla.onNodeWithText("Términos").performScrollTo().assertExists()
    }
}
