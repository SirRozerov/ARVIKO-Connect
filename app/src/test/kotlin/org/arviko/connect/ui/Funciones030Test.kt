package org.arviko.connect.ui

import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.parser.EstadoRecarga
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Funciones030Test {
    private val planes = CargadorCatalogo.incluido().planes
    private val hoy = LocalDate.of(2026, 12, 10)

    @Test fun conMuchoSaldoAlcanzanTodosLosPlanesComprables() {
        val a = queMeAlcanza(1_000_000_00, planes)
        val comprables = planes.filter { it.verificado && seCompraAqui(it) }
        assertEquals(comprables.size, a.alcanzan.size)
        assertNull(a.siguiente)
        assertEquals(a.alcanzan.map { it.centimos() }.sortedDescending(), a.alcanzan.map { it.centimos() })
    }

    @Test fun sinSaldoDiceCuantoFaltaParaElMasBarato() {
        val a = queMeAlcanza(0, planes)
        assertTrue(a.alcanzan.isEmpty())
        val barato = planes.filter { it.verificado && seCompraAqui(it) }.minOf { it.centimos() }
        assertEquals(barato, a.faltaCentimos)
        assertTrue(resumenAlcance(a).startsWith("Te faltan"))
    }

    @Test fun elSiguientePlanEsElMasBaratoQueNoAlcanza() {
        val precios = planes.filter { it.verificado && seCompraAqui(it) }.map { it.centimos() }.distinct().sorted()
        val saldo = precios[1]
        val a = queMeAlcanza(saldo, planes)
        assertTrue(a.alcanzan.all { it.centimos() <= saldo })
        assertEquals(precios[2], a.siguiente!!.centimos())
        assertEquals(precios[2] - saldo, a.faltaCentimos)
    }

    @Test fun losPlanesSinVerificarNoSeOfrecen() {
        val sinVerificar = planes.filter { seCompraAqui(it) }.map { it.copy(verificado = false) }
        assertTrue(queMeAlcanza(1_000_000_00, sinVerificar).alcanzan.isEmpty())
    }

    @Test fun saldoDeLaRespuestaReal() {
        assertEquals(896L, saldoCupDe("Saldo: 8.96 CUP. Datos: 1.91 GB. Voz: 44:53:04. SMS: 1875. Linea activa hasta 23-10-27 vence 20-04-28."))
        assertNull(saldoCupDe(null))
    }

    @Test fun franjaDeRecargaDiceFechaYDias() {
        val (t, _) = textoFranjaRecarga(EstadoRecarga.Bloqueada(LocalDate.of(2026, 12, 27), false), hoy)
        assertTrue(t, t.startsWith("Puedes recargar desde el 28 dic"))
        assertTrue(t, t.endsWith("Faltan 18 días"))
        assertTrue(textoFranjaRecarga(EstadoRecarga.Disponible(null, true), hoy).first.contains("estimado"))
        assertTrue(textoFranjaRecarga(null, hoy).first.startsWith("¿Cuándo puedo recargar?"))
    }

    @Test fun numeroPropioAceptaSoloMovilesCubanos() {
        assertEquals("51234567", NumeroPropio.normalizar("+53 5 123 4567"))
        assertEquals("61234567", NumeroPropio.normalizar("6123-4567"))
        assertNull(NumeroPropio.normalizar("71234567"))
        assertNull(NumeroPropio.normalizar("5123456"))
        assertTrue(mensajePedirSaldo("51234567").contains("51234567"))
    }

    @Test fun duracionesLegibles() {
        assertEquals("45 min", duracionTexto(45))
        assertEquals("2 h", duracionTexto(120))
        assertEquals("1 h 5 min", duracionTexto(65))
        assertFalse(duracionTexto(0).isEmpty())
    }
}
