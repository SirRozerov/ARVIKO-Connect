package org.arviko.connect.core.catalog

import org.junit.jupiter.api.Assertions.assertEquals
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
        esperados.forEach { (id, codigo) ->
            val paso = FlujoCompra.primerPaso(c.planes.first { it.id == id }.contratable())
            assertEquals(codigo, (paso as PasoCompra.Resumen).codigo, id)
        }
    }
}
