package org.arviko.connect.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.Marca
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.core.designsystem.esquemaDe
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h640dp-xhdpi")
class CristalTest {
    @get:Rule val regla = createComposeRule()

    private fun contraste(a: Color, b: Color): Double {
        val (x, y) = a.luminance().toDouble() to b.luminance().toDouble()
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private val peoresFondos = listOf(Color.Black, Marca.Azul, Marca.AzulClaro, Color.White)

    @Test fun apagadoDeFabrica() = assertFalse(AjustesApariencia().cristal)

    @Test fun textoDelTemaSeLeeSobreElCristal() {
        for (oscuro in listOf(true, false)) for (desenfoque in listOf(true, false)) {
            val esquema = esquemaDe(oscuro, false)
            val p = pinturaCristal(oscuro, desenfoque)
            val realistas = if (oscuro) listOf(Color.Black, Marca.Azul, Marca.AzulClaro) else listOf(Color.White, Marca.AzulClaro, Marca.Azul)
            for (fondo in realistas) {
                val vidrio = p.tinte.copy(alpha = p.alfaTinte).compositeOver(fondo)
                assertTrue("onSurface oscuro=$oscuro desenfoque=$desenfoque sobre $fondo", contraste(esquema.onSurface, vidrio) >= 7.0)
                assertTrue("onSurfaceVariant oscuro=$oscuro desenfoque=$desenfoque sobre $fondo", contraste(esquema.onSurfaceVariant, vidrio) >= 4.5)
            }
        }
    }

    @Test fun textoBlancoSeLeeSobreBotonesYTarjetaDeCristal() {
        val bases = listOf(AZUL_CRISTAL, Color(0xFFC62828), Color(0xFF0743B8), Color(0xFF020F4F))
        for (b in bases) for (fondo in listOf(Color.White, Color(0xFFE8EDF7), Color.Black)) {
            val v = b.copy(alpha = ALFA_COLOR).compositeOver(fondo)
            assertTrue("blanco sobre $b/$fondo", contraste(Color.White, v) >= 4.5)
        }
    }

    private fun pintaSinFallar(modo: ModoTema) {
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = modo, cristal = true)) }
        regla.onNodeWithText("Apariencia").performClick()
        regla.mainClock.advanceTimeBy(1_000)
        regla.onNodeWithText("Modo cristal").assertExists()
    }

    @Test fun cristalOscuroPintaSinFallar() = pintaSinFallar(ModoTema.OSCURO)

    @Test fun cristalClaroPintaSinFallar() = pintaSinFallar(ModoTema.CLARO)
}
