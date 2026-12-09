package org.arviko.connect.core.parser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class RecargaTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val hoy = d("2026-12-09")

    /** Texto real de *222*732# (captura de Roz, 9 dic 2026). */
    private val REAL = "Ud ha alcanzado el monto de recarga permitido de 360 CUP. Puede recargar posterior al dia 27-12-26"

    @Test fun `respuesta real de ETECSA`() {
        val e = ParserRecarga.parsear(REAL, hoy) as EstadoRecarga.Bloqueada
        assertEquals(d("2026-12-27"), e.posteriorA)
        assertEquals(d("2026-12-28"), e.desde)
        assertEquals(19, e.diasQueFaltan(hoy))
        assertEquals(false, e.estimado)
    }

    @Test fun `si la fecha ya paso se puede recargar`() {
        assertTrue(ParserRecarga.parsear(REAL, d("2026-12-28")) is EstadoRecarga.Disponible)
        assertEquals(0, (ParserRecarga.parsear(REAL, d("2026-12-27")) as EstadoRecarga.Bloqueada).diasQueFaltan(d("2026-12-28")))
    }

    @Test fun `otros formatos de fecha`() {
        assertEquals(d("2027-01-05"), ParserRecarga.fecha("posterior al 05/01/2027", hoy))
        assertEquals(d("2026-12-27"), ParserRecarga.fecha("posterior al 27 de diciembre", hoy))
        assertEquals(d("2027-01-03"), ParserRecarga.fecha("despues del 3 de enero", hoy))
        assertEquals(d("2027-02-01"), ParserRecarga.fecha("1 de febrero de 2027", hoy))
    }

    @Test fun `texto desconocido se ensena tal cual`() {
        val e = ParserRecarga.parsear("Servicio no disponible", hoy)
        assertEquals(EstadoRecarga.SinInterpretar("Servicio no disponible"), e)
    }

    @Test fun `estimado sin recargas`() = assertEquals(EstadoRecarga.Disponible(360, true), EstimadorRecarga.estimar(emptyList(), hoy))

    @Test fun `estimado con una recarga`() =
        assertEquals(EstadoRecarga.Disponible(260, true), EstimadorRecarga.estimar(listOf(Recarga(d("2026-12-01"), 100)), hoy))

    @Test fun `estimado con el tope alcanzado`() {
        val e = EstimadorRecarga.estimar(listOf(Recarga(d("2026-11-28"), 200), Recarga(d("2026-12-05"), 160)), hoy)
        assertEquals(EstadoRecarga.Bloqueada(d("2026-12-27"), true), e)
        assertEquals(d("2026-12-28"), (e as EstadoRecarga.Bloqueada).desde)
    }

    @Test fun `la ventana vieja no cuenta`() {
        val e = EstimadorRecarga.estimar(listOf(Recarga(d("2026-10-01"), 360), Recarga(d("2026-12-02"), 50)), hoy)
        assertEquals(EstadoRecarga.Disponible(310, true), e)
    }

    @Test fun `cambio de anio`() {
        val e = EstimadorRecarga.estimar(listOf(Recarga(d("2026-12-20"), 360)), d("2027-01-02"))
        assertEquals(EstadoRecarga.Bloqueada(d("2027-01-18"), true), e)
        assertTrue(EstimadorRecarga.estimar(listOf(Recarga(d("2026-12-20"), 360)), d("2027-01-19")) is EstadoRecarga.Disponible)
    }
}
