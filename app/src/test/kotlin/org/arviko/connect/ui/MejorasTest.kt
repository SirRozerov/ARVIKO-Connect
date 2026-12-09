package org.arviko.connect.ui

import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.Moneda
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.Alertas
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.telefonia.sinCobertura
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MejorasTest {
    private val planes = CargadorCatalogo.incluido().planes
    private fun compra(id: String, ms: Long) = CompraApuntada(subId = 1, productoId = id, nombre = id, centimos = 100, fechaMs = ms)

    @Test fun barraFrenteALoComprado() {
        val gb2 = planes.first { it.id == "comb-120" }.contenido.datosMb!!
        val mitad = Cantidad.Datos(gb2 * 1024 * 1024 / 2)
        assertEquals(0.5f, fraccionQueda(TipoConsulta.DATOS, mitad, listOf(compra("comb-120", 2)), emptyList(), planes)!!, 0.01f)
        // Sin compra apuntada: no se inventa referencia.
        assertNull(fraccionQueda(TipoConsulta.DATOS, mitad, emptyList(), emptyList(), planes))
        // Saldo frente a la última recarga.
        val r = listOf(RecargaApuntada(subId = 1, diaEpoca = 10, importeCup = 200))
        assertEquals(0.25f, fraccionQueda(TipoConsulta.SALDO, Cantidad.Dinero(5000, Moneda.CUP), emptyList(), r, planes)!!, 0.01f)
        // Más de lo comprado (acumulado): la barra llena, no pasa de 1.
        assertEquals(1f, fraccionQueda(TipoConsulta.DATOS, Cantidad.Datos(gb2 * 1024 * 1024 * 3), listOf(compra("comb-120", 2)), emptyList(), planes)!!)
    }

    @Test fun pocosDatos() {
        assertTrue(Alertas.pocosDatos(150L * 1024 * 1024))
        assertFalse(Alertas.pocosDatos(300L * 1024 * 1024))
    }

    @Test fun coberturaSoloCuandoAndroidLoDiceClaro() {
        assertTrue(sinCobertura(android.telephony.ServiceState.STATE_OUT_OF_SERVICE))
        assertFalse(sinCobertura(android.telephony.ServiceState.STATE_IN_SERVICE))
        assertFalse(sinCobertura(null))
    }

    @Test fun historialSabeQuePlanRepetir() {
        val e = eventos(emptyList(), listOf(compra("comb-120", 5)), emptyList()).single()
        assertEquals("comb-120", e.planId)
    }

    @Test fun numeroParaLlamarLimpio() {
        assertEquals("51234567", numeroParaLlamar("+53 5 123-4567"))
        assertEquals("51234567", numeroParaLlamar("0053 51234567"))
        assertEquals("51234567", numeroParaLlamar("51234567"))
        assertNull(numeroParaLlamar("123"))
    }
}
