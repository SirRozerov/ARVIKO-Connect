package org.arviko.connect.core.parser

import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.Confianza
import org.arviko.connect.core.model.Moneda
import org.arviko.connect.core.model.ResultadoParseo
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.model.TipoSaldo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * OJO: textos SINTÉTICOS escritos por nosotros. No son respuestas reales de ETECSA.
 * Se sustituirán por las muestras reales de la prueba de campo F2.
 */
class ParserUssdTest {
    private val hoy = LocalDate.of(2026, 12, 8)

    @Test
    fun `saldo con importe y fecha`() {
        val r = ParserUssd.parsear(TipoConsulta.SALDO, "Saldo: 123.45 CUP. Vence: 14-01-27.", hoy)
        r as ResultadoParseo.Interpretado
        assertEquals(Confianza.PROVISIONAL, r.confianza)
        val s = r.saldos.single()
        assertEquals(TipoSaldo.PRINCIPAL, s.tipo)
        assertEquals(Cantidad.Dinero(12345, Moneda.CUP), s.cantidad)
        assertEquals(LocalDate.of(2027, 1, 14), s.vence)
    }

    @Test
    fun `importe con coma decimal`() {
        val r = ParserUssd.parsear(TipoConsulta.BONO, "Bono 10,50 cup", hoy) as ResultadoParseo.Interpretado
        assertEquals(Cantidad.Dinero(1050, Moneda.CUP), r.saldos.single().cantidad)
        assertEquals(TipoSaldo.BONO, r.saldos.single().tipo)
    }

    @Test
    fun `plan combinado devuelve varios saldos`() {
        val texto = "Tarifa por consumo. Datos: 2.1 GB + 300 MB nacionales. Voz: 00:15:00. SMS: 20 SMS. Vence 10-01-2027"
        val r = ParserUssd.parsear(TipoConsulta.DATOS, texto, hoy) as ResultadoParseo.Interpretado
        assertEquals(2, r.saldos.count { it.tipo == TipoSaldo.DATOS })
        assertEquals(Cantidad.Tiempo(900), r.saldos.single { it.tipo == TipoSaldo.VOZ }.cantidad)
        assertEquals(Cantidad.Mensajes(20), r.saldos.single { it.tipo == TipoSaldo.SMS }.cantidad)
    }

    @Test
    fun `texto desconocido no inventa valores`() {
        val texto = "Su solicitud no puede ser procesada en este momento"
        val r = ParserUssd.parsear(TipoConsulta.SALDO, texto, hoy)
        assertInstanceOf(ResultadoParseo.NoInterpretado::class.java, r)
        assertEquals(texto, r.respuestaCruda)
    }

    @Test
    fun `fecha imposible se ignora`() {
        val r = ParserUssd.parsear(TipoConsulta.SALDO, "Saldo 5 CUP vence 45-13-27", hoy) as ResultadoParseo.Interpretado
        assertEquals(null, r.saldos.single().vence)
    }

    @Test
    fun `respuesta vacia`() {
        assertInstanceOf(ResultadoParseo.NoInterpretado::class.java, ParserUssd.parsear(TipoConsulta.SALDO, "  ", hoy))
    }
}
