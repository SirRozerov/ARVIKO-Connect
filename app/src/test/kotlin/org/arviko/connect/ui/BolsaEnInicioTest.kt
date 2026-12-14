package org.arviko.connect.ui

import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.parser.BolsaDiaria
import org.arviko.connect.datos.ConsultaGuardada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Textos reales de Roz (11 dic 2026): la Bolsa Diaria activa no salía y «¿Qué me alcanza?» la volvía a proponer. */
class BolsaEnInicioTest {
    private val ahora = 1_800_000_000_000L
    private val hora = 3_600_000L
    private val enUso = "Tarifa: No activa. Diaria: 194 MB validos 24 horas. toDus: 1024.00 MB no activos. Datos: 829.39 MB validos 21 dias."
    private val sinEmpezar = "Tarifa: No activa. Diaria: 200 MB no activos. Datos: 829.39 MB validos 21 dias."
    private val sinBolsa = "Tarifa: No activa. toDus: 1024.00 MB no activos. Datos: 829.39 MB validos 21 dias."
    private val bono = "Datos.cu 259 MB vence 01-01-27"

    private fun datos(texto: String, haceMs: Long) = ConsultaGuardada(subId = 1, tipo = "DATOS", codigo = "*222*328#", respuesta = texto, fechaMs = ahora - haceMs)

    @Test fun bolsaEnUsoSaleMientrasDuran() {
        assertEquals(BolsaDiaria(194L * 1024 * 1024, true, 24), bolsaVigente(datos(enUso, 2 * hora), ahora))
        assertNull("pasadas sus 24 h ya no se enseña", bolsaVigente(datos(enUso, 25 * hora), ahora))
    }

    @Test fun bolsaSinEmpezarAguantaTresDias() {
        assertFalse(bolsaVigente(datos(sinEmpezar, 48 * hora), ahora)!!.activa)
        assertNull(bolsaVigente(datos(sinEmpezar, 73 * hora), ahora))
    }

    @Test fun sinBolsaOSinConsultaNoHayNada() {
        assertNull(bolsaVigente(datos(sinBolsa, hora), ahora))
        assertNull(bolsaVigente(null, ahora))
    }

    @Test fun conBolsaNoSeProponeOtroPlanDiario() {
        val planes = CargadorCatalogo.incluido().planes
        // Saldo de la captura de Roz: «Te faltan 23,04 CUP para Plan Diario 200 MB».
        val antes = queMeAlcanza(196, planesSinBolsa(planes, conBolsa = false))
        assertTrue(antes.grupos.any { it.siguiente?.id == "datos-diaria-25" })
        val ahoraConBolsa = queMeAlcanza(196, planesSinBolsa(planes, conBolsa = true))
        assertTrue(ahoraConBolsa.grupos.none { g -> g.siguiente?.id?.startsWith("datos-diaria") == true || g.alcanzan.any { it.id.startsWith("datos-diaria") } })
    }

    @Test fun elBonoRealNoSeConfundeConLaBolsa() {
        assertNull(org.arviko.connect.core.parser.bolsaDiaria(bono))
        assertEquals("Tu bono es de 259 MB", mensajeConsulta(TipoConsulta.BONO, bono))
    }
}
