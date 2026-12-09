package org.arviko.connect.ui

import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.Moneda
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.core.parser.Recarga
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecargaInicioTest {
    private val hoy = LocalDate.of(2026, 12, 9)
    private val real = "Ud ha alcanzado el monto de recarga permitido de 360 CUP. Puede recargar posterior al dia 27-12-26"

    @Test fun respuestaRealDaFechaYDias() {
        val e = estadoRecarga(real, emptyList(), hoy)!!
        assertEquals("Podrás recargar después del 27 de diciembre" to "Faltan 19 días", textosRecarga(e, hoy))
    }

    @Test fun pasadaLaFechaYaSePuede() {
        val e = estadoRecarga(real, emptyList(), LocalDate.of(2026, 12, 28))!!
        assertEquals("Ya puedes recargar", textosRecarga(e, LocalDate.of(2026, 12, 28)).first)
    }

    @Test fun faltaUnDia() {
        val d = LocalDate.of(2026, 12, 27)
        assertEquals("Falta 1 día", textosRecarga(estadoRecarga(real, emptyList(), d)!!, d).second)
    }

    @Test fun sinFechaSeEnsenaTalCual() {
        val e = estadoRecarga("Servicio no disponible", emptyList(), hoy)
        assertTrue(e is EstadoRecarga.SinInterpretar)
        assertEquals("Servicio no disponible", textosRecarga(e!!, hoy).first)
    }

    @Test fun sinRespuestaUsaLasRecargasApuntadas() {
        val e = estadoRecarga(null, listOf(Recarga(LocalDate.of(2026, 12, 1), 360)), hoy)
        assertTrue(e is EstadoRecarga.Bloqueada && e.estimado)
        assertEquals("Faltan 22 días", textosRecarga(e!!, hoy).second)
    }

    @Test fun sinNadaNoSeInventa() = assertNull(estadoRecarga(null, emptyList(), hoy))

    @Test fun cantidades() {
        assertEquals("245,50 CUP", Cantidad.Dinero(24550, Moneda.CUP).texto())
        assertEquals("1,5 GB", Cantidad.Datos(1536L shl 20).texto())
        assertEquals("300 MB", Cantidad.Datos(300L shl 20).texto())
    }
}

class MensajesConsultaTest {
    private val hoy = java.time.LocalDate.of(2026, 12, 9)

    @Test fun avisos() {
        assertEquals("Tu saldo es de 250,00 CUP", mensajeConsulta(org.arviko.connect.core.model.TipoConsulta.SALDO, "Saldo: 250.00 CUP.", hoy))
        assertEquals("ETECSA respondió a tu consulta", mensajeConsulta(org.arviko.connect.core.model.TipoConsulta.SALDO, "Servicio no disponible", hoy))
        assertEquals("Podrás recargar después del 27 de diciembre · faltan 19 días",
            mensajeConsulta(org.arviko.connect.core.model.TipoConsulta.PROXIMA_RECARGA, "Puede recargar posterior al dia 27-12-26", hoy))
    }

    @Test fun numeros() {
        assertEquals("51234523", numeroCubacel("+53 5123 4523"))
        assertEquals(null, numeroCubacel("78123456"))
        assertEquals("5*****23", numeroOculto("51234523"))
    }
}
