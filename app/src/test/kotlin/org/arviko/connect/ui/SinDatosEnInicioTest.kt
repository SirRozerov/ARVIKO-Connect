package org.arviko.connect.ui

import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.ConsultaGuardada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Roz (18 dic 2026): sin datos móviles, Inicio enseñaba «Datos 1 GB» (el toDus «no activo» de *222*328#). */
class SinDatosEnInicioTest {
    private fun consulta(tipo: String, texto: String, fechaMs: Long) = ConsultaGuardada(subId = 1, tipo = tipo, codigo = "", respuesta = texto, fechaMs = fechaMs)
    private val sinDatos222 = "Saldo: 1.96 CUP. Voz: 00:10:00. SMS: 20. Linea activa hasta 23-10-27 vence 20-04-28."
    private val soloToDus = "Tarifa: No activa. toDus: 1024.00 MB no activos."

    @Test fun toDusNoActivoNoEsDatos() {
        val (p, _) = recursoDe(TipoConsulta.DATOS, consulta("SALDO", sinDatos222, 2), consulta("DATOS", soloToDus, 1))
        assertNull(p)
    }

    @Test fun detalleViejoConDatosNoGanaA222SinDatos() {
        val viejo = "Tarifa: No activa. Datos: 829.39 MB validos 21 dias."
        val (p, _) = recursoDe(TipoConsulta.DATOS, consulta("SALDO", sinDatos222, 2), consulta("DATOS", viejo, 1))
        assertNull(p)
    }

    @Test fun detalleMasNuevoSiManda() {
        val nuevo = "Tarifa: No activa. Datos: 829.39 MB validos 21 dias."
        val (p, _) = recursoDe(TipoConsulta.DATOS, consulta("SALDO", sinDatos222, 1), consulta("DATOS", nuevo, 2))
        assertEquals(829.39 * 1024 * 1024, (p!!.cantidad as org.arviko.connect.core.model.Cantidad.Datos).bytes.toDouble(), 1.0)
    }
}
