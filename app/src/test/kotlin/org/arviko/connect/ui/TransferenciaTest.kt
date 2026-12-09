package org.arviko.connect.ui

import org.arviko.connect.telefonia.esErrorTemporal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Números ficticios. */
class TransferenciaTest {
    @Test fun codigo() {
        assertEquals("*234*1*51234567*1234*120#", codigoTransferencia("51234567", "1234".toCharArray(), 120))
        assertNull(codigoTransferencia("5123456", "1234".toCharArray(), 120))
        assertNull(codigoTransferencia("51234567", "12*4".toCharArray(), 120))
        assertNull(codigoTransferencia("51234567", "123".toCharArray(), 120))
        assertNull(codigoTransferencia("51234567", "1234".toCharArray(), 0))
    }

    @Test fun respuestas() {
        val ok = interpretarTransferencia("Usted ha transferido 120 CUP al numero 51234567. Saldo principal 110.6 CUP, linea activa hasta 2027-10-23", 120, "5*****67")
        assertTrue(ok.exito); assertEquals("Transferiste 120 CUP a 5*****67", ok.titulo); assertEquals("Tu saldo ahora: 110,60 CUP", ok.detalle)
        val sin = interpretarTransferencia("Transferencia de saldo fallida. Ud tiene solo 114.6 CUP.", 120, "5*****67")
        assertFalse(sin.exito); assertEquals("No tienes saldo suficiente", sin.titulo)
        assertEquals("El PIN no es correcto", interpretarTransferencia("Clave incorrecta", 120, "x").titulo)
        val raro = interpretarTransferencia("Algo nuevo", 120, "x")
        assertFalse(raro.exito); assertEquals("Algo nuevo", raro.respuesta)
    }

    @Test fun errorTemporal() {
        assertTrue(esErrorTemporal("Error Temporal"))
        assertTrue(esErrorTemporal("ERROR TEMPORAL. Intente más tarde"))
        assertFalse(esErrorTemporal("Saldo: 8.96 CUP. Linea activa hasta 2027-10-23"))
    }

    @Test fun recarga() {
        assertEquals("*662*1234567890123456#", codigoRecarga("1234567890123456".toCharArray()))
        assertNull(codigoRecarga("12345".toCharArray()))
        assertNull(codigoRecarga("1234567890#23456".toCharArray()))
        assertEquals("Ya llegaste al tope de recarga", interpretarRecarga("Usted alcanzo el monto de recarga permitido en 30 dias (360 CUP)").titulo)
        assertEquals("ETECSA no aceptó el código", interpretarRecarga("Tarjeta invalida").titulo)
        assertFalse(interpretarRecarga("Algo nuevo").exito)
    }
}

class PlanHabitualTest {
    private val planes = org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes
    private fun compra(id: String, ms: Long) = org.arviko.connect.datos.CompraApuntada(subId = 1, productoId = id, nombre = id, centimos = 100, fechaMs = ms)

    @Test fun elQueMasCompras() {
        val ahora = 100L * 24 * 3600 * 1000
        val dia = 24 * 3600 * 1000L
        assertNull(planHabitual(listOf(compra("comb-120", ahora)), planes, ahora))
        val r = planHabitual(listOf(compra("comb-120", ahora), compra("comb-120", ahora - dia), compra("sms-20", ahora),
            compra(TRANSFERENCIA, ahora), compra(TRANSFERENCIA, ahora)), planes, ahora)
        assertEquals("comb-120", r!!.first.id); assertEquals(2, r.second)
        // Más de 90 días: no cuenta.
        assertNull(planHabitual(listOf(compra("comb-120", 0), compra("comb-120", 1)), planes, ahora))
    }

    @Test fun autoActualizar() {
        assertFalse(AutoActualizar.toca(false, null, 0))
        assertTrue(AutoActualizar.toca(true, null, 0))
        assertFalse(AutoActualizar.toca(true, 0, AutoActualizar.VIEJO_MS - 1))
        assertTrue(AutoActualizar.toca(true, 0, AutoActualizar.VIEJO_MS + 1))
    }
}
