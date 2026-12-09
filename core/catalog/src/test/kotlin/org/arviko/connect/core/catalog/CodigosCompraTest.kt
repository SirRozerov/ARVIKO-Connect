package org.arviko.connect.core.catalog

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Cada producto con su código exacto del menú *133# (sin el 1 de confirmar). */
class CodigosCompraTest {
    private val esperados = mapOf(
        "datos-240" to "*133*1*4*1#", "comb-120" to "*133*1*4*2#", "comb-240" to "*133*1*4*3#", "comb-360" to "*133*1*4*4#",
        "datos-diaria-25" to "*133*1*3#", "todus-600" to "*133*1*2#",
        "sms-20" to "*133*2*1#", "sms-50" to "*133*2*2#", "sms-90" to "*133*2*3#", "sms-120" to "*133*2*4#",
        "voz-5" to "*133*3*1#", "voz-10" to "*133*3*2#", "voz-15" to "*133*3*3#", "voz-25" to "*133*3*4#", "voz-40" to "*133*3*5#",
    )

    @Test fun cadaProductoSuCodigo() {
        val c = CargadorCatalogo.incluido()
        val conCodigo = c.planes.filter { it.codigoDirecto != null }.associate { it.id to it.codigoDirecto!!.codigo }
        assertEquals(esperados, conCodigo)
        // Solo los probados en un móvil se marcan directos; el resto va por el menú *133# guiado.
        val probados = setOf("datos-240", "comb-120", "comb-240", "comb-360", "datos-diaria-25", "sms-20")
        esperados.forEach { (id, codigo) ->
            val paso = FlujoCompra.primerPaso(c.planes.first { it.id == id }.contratable())
            if (id in probados) assertEquals(codigo, (paso as PasoCompra.Resumen).codigo, id)
            else assertTrue(paso is PasoCompra.Menu133, "$id no debe marcarse solo")
        }
        // Caso real (9 dic 2026): Roz marcó *133*1*4*1# a mano y ETECSA pidió confirmar 4.5GB x 240: va directo.
        assertEquals(PasoCompra.Resumen("*133*1*4*1#", true, FlujoCompra.primerPaso(c.planes.first { it.id == "datos-240" }.contratable()).let { (it as PasoCompra.Resumen).guia }), FlujoCompra.primerPaso(c.planes.first { it.id == "datos-240" }.contratable()))
    }

    /** Roz (9 dic 2026): en la app no se enseña ningún número ni dato sin confirmar. */
    @Test fun nadaSinConfirmarALaVista() {
        val c = CargadorCatalogo.incluido()
        assertTrue(c.infoUtil.none { it.porConfirmar }, "info útil por confirmar")
        assertTrue(c.infoUtil.none { it.numero == "118" || it.numero == "080043434" })
        c.planes.filter { Canal.USSD_133 in it.canales && it.codigoDirecto != null }.forEach { p ->
            assertTrue(p.verificado, "${p.id} sin verificar")
            assertTrue(p.contenido.nota.orEmpty().contains("confirmar", ignoreCase = true).not(), "${p.id}: nota por confirmar")
        }
    }
}
