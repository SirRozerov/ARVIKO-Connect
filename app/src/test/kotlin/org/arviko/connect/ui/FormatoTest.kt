package org.arviko.connect.ui

import org.arviko.connect.core.catalog.Contenido
import org.arviko.connect.core.designsystem.escalaLetra
import org.junit.Assert.assertEquals
import org.junit.Test
import androidx.compose.ui.graphics.luminance

class FormatoTest {
    @Test fun fechaCortaGiraLaFecha() = assertEquals("08-12-2026", fechaCorta("2026-12-08"))

    @Test fun precioSinDecimalesInutiles() {
        assertEquals("120", precioTexto(120.0))
        assertEquals("4,50", precioTexto(4.5))
    }

    @Test fun resumenDelContenido() {
        assertEquals(listOf("2 GB", "15 min", "20 SMS"), Contenido(datosMb = 2048, vozMin = 15, sms = 20).resumen())
        assertEquals(listOf("4,5 GB"), Contenido(datosMb = 4608).resumen())
        assertEquals(listOf("600 MB"), Contenido(datosMb = 600).resumen())
        assertEquals(listOf("60 h", "2 Mbps"), Contenido(horas = 60, velocidadMbps = 2.0).resumen())
    }

    @Test fun letraGrandeNoPasaDeDosVeces() {
        val G = org.arviko.connect.core.designsystem.TamanoLetra.GRANDE
        assertEquals(1.15f, escalaLetra(1f, G), 0.001f)
        assertEquals(1f, escalaLetra(1f, org.arviko.connect.core.designsystem.TamanoLetra.NORMAL), 0.001f)
        assertEquals(1.3f, escalaLetra(1f, org.arviko.connect.core.designsystem.TamanoLetra.MUY_GRANDE), 0.001f)
        assertEquals(2f, escalaLetra(1.9f, G), 0.001f)
        assertEquals(2.5f, escalaLetra(2.5f, G), 0.001f)
    }

    @Test fun cantidadesDelSaldo() {
        assertEquals(245.5, cantidad("245,50")!!, 0.0001)
        assertEquals(1200.0, cantidad("1.200,00")!!, 0.0001)
        assertEquals(null, cantidad("Sin bono"))
        assertEquals("245,50", cantidadTexto(245.5))
        assertEquals("0,00", cantidadTexto(0.0))
    }

    /** Negro puro: fondo #000 y los textos siguen legibles (contraste WCAG AA ≥ 4,5). */
    @Test fun negroPuroContraste() {
        val e = org.arviko.connect.core.designsystem.esquemaDe(oscuro = true, negroPuro = true)
        assertEquals(androidx.compose.ui.graphics.Color.Black, e.background)
        fun lum(c: androidx.compose.ui.graphics.Color) = c.luminance()
        fun contraste(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color) =
            (maxOf(lum(a), lum(b)) + 0.05f) / (minOf(lum(a), lum(b)) + 0.05f)
        listOf(e.onBackground to e.background, e.onSurfaceVariant to e.surfaceContainer, e.primary to e.background,
            e.onSurface to e.surfaceContainerHighest).forEach { (t, f) -> org.junit.Assert.assertTrue(contraste(t, f) >= 4.5f) }
    }

    /** Paleta azul de ARVIKO: AA (4,5:1) en claro, oscuro y negro puro para textos y botones. */
    @Test fun paletaAzulContrasteAA() {
        fun contraste(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color) =
            (maxOf(a.luminance(), b.luminance()) + 0.05f) / (minOf(a.luminance(), b.luminance()) + 0.05f)
        listOf(false to false, true to false, true to true).forEach { (oscuro, negro) ->
            val e = org.arviko.connect.core.designsystem.esquemaDe(oscuro, negro)
            listOf("primario/fondo" to (e.primary to e.background), "primario/tarjeta" to (e.primary to e.surfaceContainer),
                "texto botón" to (e.onPrimary to e.primary), "secundario/tarjeta" to (e.secondary to e.surfaceContainer),
                "contenedor" to (e.onPrimaryContainer to e.primaryContainer), "texto suave" to (e.onSurfaceVariant to e.surfaceContainerHigh),
            ).forEach { (que, par) ->
                val r = contraste(par.first, par.second)
                org.junit.Assert.assertTrue("$que oscuro=$oscuro negro=$negro: $r", r >= 4.5f)
            }
        }
    }
}
