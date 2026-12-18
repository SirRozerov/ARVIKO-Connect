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

    /** Respuesta REAL de ETECSA (9 dic 2026, *222*328#): toDus no debe tapar los datos. */
    @Test
    fun `datos reales con toDus no activo`() {
        val r = ParserUssd.parsear(TipoConsulta.DATOS,
            "Tarifa: No activa. toDus: 1024.00 MB no activos. Datos: 1.91 GB validos 23 dias.", hoy) as ResultadoParseo.Interpretado
        val primero = r.saldos.first()
        assertEquals((1.91 * 1024 * 1024 * 1024).toLong(), (primero.cantidad as Cantidad.Datos).bytes)
        assertEquals(hoy.plusDays(23), primero.vence)
        assertEquals(1, r.saldos.count { it.tipo == TipoSaldo.DATOS })
    }

    @Test
    fun `solo toDus no activo no cuenta como datos`() {
        val r = ParserUssd.parsear(TipoConsulta.DATOS, "Tarifa: No activa. toDus: 1024.00 MB no activos.", hoy)
        assertInstanceOf(ResultadoParseo.NoInterpretado::class.java, r)
    }

    /** Respuesta REAL de *222# (9 dic 2026): una consulta trae saldo, datos, voz y SMS. */
    @Test
    fun `saldo 222 real trae todos los recursos`() {
        val r = ParserUssd.parsear(TipoConsulta.SALDO,
            "Saldo: 8.96 CUP. Datos: 1.91 GB. Voz: 44:53:04. SMS: 1875. Linea activa hasta 23-10-27 vence 20-04-28.", hoy)
            as ResultadoParseo.Interpretado
        assertEquals(896L, (r.saldos.first { it.tipo == TipoSaldo.PRINCIPAL }.cantidad as Cantidad.Dinero).centimos)
        assertEquals((1.91 * 1024 * 1024 * 1024).toLong(), (r.saldos.first { it.tipo == TipoSaldo.DATOS }.cantidad as Cantidad.Datos).bytes)
        assertEquals(44L * 3600 + 53 * 60 + 4, (r.saldos.first { it.tipo == TipoSaldo.VOZ }.cantidad as Cantidad.Tiempo).segundos)
        assertEquals(1875, (r.saldos.first { it.tipo == TipoSaldo.SMS }.cantidad as Cantidad.Mensajes).cantidad)
    }
}
