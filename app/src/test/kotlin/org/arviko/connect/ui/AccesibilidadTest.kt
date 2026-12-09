package org.arviko.connect.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.arviko.connect.core.designsystem.ConnectTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mejora 12: TalkBack dice cuántas cifras del PIN van, nunca cuáles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class AccesibilidadTest {
    @get:Rule val regla = createComposeRule()

    @Test fun elPinSeAnunciaSinDecirLasCifras() {
        regla.setContent { ConnectTheme { TecladoPin("Escribe tu PIN", null, null, {}) } }
        regla.onNodeWithContentDescription("PIN vacío").assertExists()
        regla.onNodeWithContentDescription("7").performScrollTo().performClick()
        regla.onNodeWithContentDescription("3").performScrollTo().performClick()
        regla.onNodeWithContentDescription("2 cifras escritas").assertExists()
        regla.onNodeWithContentDescription("Borrar").performScrollTo().performClick()
        regla.onNodeWithContentDescription("1 cifra escrita").assertExists()
    }
}
