package org.arviko.connect.ui

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.click
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeslizarTest {
    @get:Rule val regla = createComposeRule()
    private var veces = 0

    private fun pintar() = regla.setContent { ConfirmarDeslizando("Comprar ahora", { veces++ }) }

    @Test fun unToqueNoConfirmaYDeslizarHastaElFinalSi() {
        pintar()
        regla.onNodeWithTag("deslizar-confirmar").performTouchInput { click(centerLeft + androidx.compose.ui.geometry.Offset(20f, 0f)) }
        assertEquals(0, veces)
        regla.onNodeWithTag("deslizar-confirmar").performTouchInput { swipeRight(startX = left + 20f, endX = left + width * 0.4f) }
        regla.waitForIdle()
        assertEquals("A medio camino vuelve atrás", 0, veces)
        regla.onNodeWithTag("deslizar-confirmar").performTouchInput { swipeRight(startX = left + 20f, endX = right, durationMillis = 400) }
        regla.waitForIdle()
        assertEquals(1, veces)
        regla.onNodeWithTag("deslizar-confirmar").performTouchInput { swipeRight(startX = left + 20f, endX = right, durationMillis = 400) }
        regla.waitForIdle()
        assertEquals("No se confirma dos veces", 1, veces)
    }

    @Test fun laAccionDeAccesibilidadConfirma() {
        pintar()
        regla.onNodeWithTag("deslizar-confirmar").assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, veces)
    }

    @Test fun conTalkBackEsUnBotonNormal() {
        val am = RuntimeEnvironment.getApplication().getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        shadowOf(am).setEnabled(true); shadowOf(am).setTouchExplorationEnabled(true)
        pintar()
        regla.onNodeWithTag("deslizar-confirmar").performClick()
        assertEquals(1, veces)
    }
}
