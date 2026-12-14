package org.arviko.connect.core.parser

import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.ResultadoParseo
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.model.TipoSaldo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

class BolsaDiariaTest {
    private val hoy = LocalDate.of(2026, 12, 11)
    private val mb = 1024L * 1024

    /** Respuesta REAL de *222*328# (11 dic 2026): bolsa diaria comprada pero no activa. */
    private val real328 = "Tarifa: No activa. Diaria: 200 MB no activos. toDus: 1024.00 MB no activos. Datos: 829.55 MB validos 21 dias."

    /** Respuesta REAL de *222# (11 dic 2026): datos en MB. */
    private val real222 = "Saldo: 1.96 CUP. Datos: 829.55 MB. Voz: 44:52:56. SMS: 1863. Linea activa hasta 23-10-27 vence 20-04-28."

    @Test fun `bolsa no activa real no se muestra`() {
        assertEquals(BolsaDiaria(200 * mb, activa = false), bolsaDiaria(real328))
    }

    @Test fun `la diaria no tapa los datos generales`() {
        val r = ParserUssd.parsear(TipoConsulta.DATOS, real328, hoy) as ResultadoParseo.Interpretado
        assertEquals((829.55 * mb).toLong(), (r.saldos.first().cantidad as Cantidad.Datos).bytes)
        assertEquals(hoy.plusDays(21), r.saldos.first().vence)
    }

    @Test fun `datos en MB del 222 real`() {
        val r = ParserUssd.parsear(TipoConsulta.SALDO, real222, hoy) as ResultadoParseo.Interpretado
        assertEquals(196L, (r.saldos.first { it.tipo == TipoSaldo.PRINCIPAL }.cantidad as Cantidad.Dinero).centimos)
        assertEquals((829.55 * mb).toLong(), (r.saldos.first { it.tipo == TipoSaldo.DATOS }.cantidad as Cantidad.Datos).bytes)
        assertEquals(1863, (r.saldos.first { it.tipo == TipoSaldo.SMS }.cantidad as Cantidad.Mensajes).cantidad)
    }

    /** Respuesta REAL de *222*328# (11 dic 2026) con la bolsa en uso. */
    @Test fun `bolsa en uso real`() {
        val real = "Tarifa: No activa. Diaria: 200 MB validos 24 horas. toDus: 1024.00 MB no activos. Datos: 829.39 MB validos 21 dias."
        assertEquals(BolsaDiaria(200 * mb, activa = true, horas = 24), bolsaDiaria(real))
        val r = ParserUssd.parsear(TipoConsulta.DATOS, real, hoy) as ResultadoParseo.Interpretado
        assertEquals((829.39 * mb).toLong(), (r.saldos.first().cantidad as Cantidad.Datos).bytes)
        assertEquals(hoy.plusDays(21), r.saldos.first().vence)
    }

    /** Respuesta REAL de *222*328# (11 dic 2026) con la bolsa ya gastándose. */
    @Test fun `bolsa gastandose real`() {
        assertEquals(BolsaDiaria(194 * mb, activa = true, horas = 24),
            bolsaDiaria("Tarifa: No activa. Diaria: 194 MB validos 24 horas. toDus: 1024.00 MB no activos. Datos: 829.39 MB validos 21 dias."))
    }

    @Test fun `decimales y GB`() {
        assertEquals(BolsaDiaria((150.5 * mb).toLong(), activa = true, horas = 3), bolsaDiaria("Diaria: 150.50 MB validos 3 horas."))
        assertEquals(BolsaDiaria(1024 * mb, activa = true, horas = null), bolsaDiaria("Diaria: 1 GB."))
    }

    /** Respuesta REAL de *222*328# (11 dic 2026) sin bolsa diaria: no sale la línea «Diaria». */
    @Test fun `sin bolsa real no se muestra`() {
        assertNull(bolsaDiaria("Tarifa: No activa. toDus: 1024.00 MB no activos. Datos: 829.55 MB validos 21 dias."))
    }

    @Test fun `sin diaria no hay bolsa`() {
        assertNull(bolsaDiaria("Tarifa: No activa. toDus: 1024.00 MB no activos. Datos: 1.91 GB validos 23 dias."))
        assertNull(bolsaDiaria(null))
    }
}
