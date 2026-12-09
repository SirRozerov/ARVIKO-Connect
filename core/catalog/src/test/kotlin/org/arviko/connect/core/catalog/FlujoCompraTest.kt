package org.arviko.connect.core.catalog

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FlujoCompraTest {
    private val catalogo = CargadorCatalogo.incluido()
    private val todo = catalogo.planes.map { it.contratable() } + catalogo.servicios.map { it.contratable() }

    @Test
    fun `sin codigos comprobados todo lo de saldo va al menu 133`() {
        todo.filter { Canal.USSD_133 in it.canales }.forEach {
            val paso = FlujoCompra.primerPaso(it) as PasoCompra.Menu133
            assertEquals("*133#", paso.codigoMenu, it.id)
            assertEquals(it.ruta133, paso.ruta, it.id)
        }
    }

    @Test
    fun `ningun codigo directo viene inventado`() {
        assertTrue(todo.all { it.codigoDirecto == null }, "los códigos directos se añaden solo tras comprobarlos en un móvil")
    }

    @Test
    fun `un codigo sin comprobar no se usa`() {
        val plan = todo.first { Canal.USSD_133 in it.canales }.copy(codigoDirecto = CodigoDirecto("*133*1#", verificadoCampo = false))
        assertTrue(FlujoCompra.primerPaso(plan) is PasoCompra.Menu133)
    }

    @Test
    fun `un codigo comprobado pasa siempre por el resumen`() {
        val plan = todo.first { Canal.USSD_133 in it.canales }.copy(codigoDirecto = CodigoDirecto("*133*1#", verificadoCampo = true))
        assertEquals(PasoCompra.Resumen("*133*1#"), FlujoCompra.primerPaso(plan))
    }

    @Test
    fun `lo que no se vende por 133 indica su canal oficial`() {
        catalogo.planes.filter { Canal.USSD_133 !in it.canales }.forEach {
            assertEquals(PasoCompra.CanalExterno(it.canales.first()), FlujoCompra.primerPaso(it.contratable()), it.id)
        }
    }

    @Test
    fun `los precios por confirmar llevan su nota`() {
        catalogo.planes.filter { !it.verificado }.forEach { assertTrue(!it.notaVerificacion.isNullOrBlank(), it.id) }
        catalogo.servicios.filter { !it.verificado }.forEach { assertTrue(!it.notaVerificacion.isNullOrBlank(), it.id) }
    }

    @Test
    fun `estan todas las ofertas pedidas`() {
        val ids = todo.map { it.id }.toSet()
        listOf("comb-120", "comb-240", "comb-360", "datos-diaria-25", "datos-240", "voz-5", "voz-10", "voz-15", "voz-25", "voz-40",
            "sms-20", "sms-50", "sms-90", "sms-120", "todus-600", "amigo-activar", "amigo-desactivar", "amigo-consultar",
            "amigo-anadir", "amigo-quitar", "consumo-habilitar", "consumo-deshabilitar")
            .forEach { assertTrue(it in ids, "falta $it") }
    }

    @Test
    fun `rutas vistas en el menu 133 del 9 de diciembre`() {
        val p = todo.associateBy { it.id }
        fun ruta(id: String) = (FlujoCompra.primerPaso(p.getValue(id)) as PasoCompra.Menu133)
        assertEquals("Pulsa 1 → 4 → 2 y luego 1 para confirmar", ruta("comb-120").pasos)
        assertEquals(listOf(1, 3), ruta("datos-diaria-25").ruta)
        assertEquals("¿Desea comprar un Plan Diario de 200 MB x 25.00? Marque 1 para confirmar.", ruta("datos-diaria-25").confirmacion)
        assertEquals(listOf(3, 5), ruta("voz-40").ruta)
        assertEquals(listOf(2, 4), ruta("sms-120").ruta)
        assertEquals(listOf(4, 3), ruta("amigo-consultar").ruta)
        assertEquals(250.0, p.getValue("voz-40").precio)
        // Lo que no sale en el menú no se manda al *133#.
        listOf("voz-80", "voz-120", "sms-200").forEach { assertTrue(Canal.USSD_133 !in p.getValue(it).canales, it) }
    }

    @Test
    fun `la ficha trae informacion oficial con fuente`() {
        assertTrue(catalogo.infoPlanes.any { CategoriaPlan.COMBINADO in it.categorias && "35 días" in it.texto })
        assertTrue(catalogo.infoPlanes.any { CategoriaPlan.EXTRA in it.categorias && "no se compran con saldo" in it.texto })
    }
}
