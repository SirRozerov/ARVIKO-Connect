package org.arviko.connect.core.catalog

/**
 * Cómo se contrata un plan o servicio (decisión de Roz, 9 dic 2026: «toco comprar y ETECSA me pide marcar 1»).
 *
 * - Con código encadenado (el camino del menú, p. ej. *133*1*4*4#, SIN la tecla de confirmar): resumen de
 *   ARVIKO → la persona toca «Comprar» → se marca el código y ETECSA pregunta «Marque 1 para confirmar».
 *
 * - Sin código directo comprobado en un móvil: primero el resumen de ARVIKO; al aceptarlo se abre el menú
 *   oficial *133# y ARVIKO dice qué teclas pulsar («1 → 4 → 2, luego 1 para confirmar»).
 * - Con código comprobado: primero el RESUMEN de ARVIKO (plan, precio, SIM, «no se puede deshacer») y,
 *   solo si la persona lo acepta, se manda el código; ETECSA vuelve a pedir confirmación en su menú.
 * - Si no se vende por *133#, se indica el canal oficial (Transfermóvil, oficina…).
 *
 * No existe ningún paso que compre sin el resumen y sin la confirmación de ETECSA.
 */
sealed interface PasoCompra {
    /** [ruta]: teclas en el menú (null si no se conoce: entonces se busca por [buscar]). */
    data class Menu133(val codigoMenu: String, val buscar: String, val ruta: List<Int>? = null,
        val rutaDeducida: Boolean = false, val confirmacion: String? = null, val esCompra: Boolean = true) : PasoCompra {
        /** «Pulsa 1 → 4 → 2 y luego 1 para confirmar». */
        val pasos: String? get() = ruta?.let { r ->
            "Pulsa " + r.joinToString(" → ") + if (esCompra) " y luego 1 para confirmar" else ""
        }
    }
    /** [comprobado] false: el código aún no se ha probado en un móvil; se avisa de comprobar que ETECSA pide confirmar. */
    data class Resumen(val codigo: String, val comprobado: Boolean = true, val guia: Menu133? = null) : PasoCompra
    data class CanalExterno(val canal: Canal) : PasoCompra
}

/** Algo que se puede contratar: un plan o un servicio del catálogo. */
data class Contratable(
    val id: String,
    val nombre: String,
    val precio: Double?,
    val canales: List<Canal>,
    val codigoDirecto: CodigoDirecto?,
    val precioPorConfirmar: Boolean,
    val ruta133: List<Int>? = null,
    val rutaDeducida: Boolean = false,
    val textoEtecsa: String? = null,
    val confirmacion: String? = null,
)

fun Plan.contratable() = Contratable(id, nombre, precio, canales, codigoDirecto, !verificado, ruta133, rutaDeducida, textoEtecsa, confirmacionEtecsa)
fun Servicio.contratable() = Contratable(id, nombre, precio, canales, codigoDirecto, !verificado, ruta133, rutaDeducida, textoEtecsa, confirmacionEtecsa)

object FlujoCompra {
    const val MENU_133 = "*133#"

    fun primerPaso(c: Contratable): PasoCompra {
        val directo = c.codigoDirecto
        val menu = PasoCompra.Menu133(MENU_133, c.textoEtecsa ?: c.nombre, c.ruta133, c.rutaDeducida, c.confirmacion,
            esCompra = c.precio != null && !c.id.endsWith("-consultar"))
        return when {
            // Solo los códigos probados en un móvil se marcan solos; los demás, por el menú *133# guiado
            // (un código mal deducido da «Opción no válida», como pasó con 4,5 GB el 9 dic 2026).
            Canal.USSD_133 in c.canales && directo != null && directo.verificadoCampo -> PasoCompra.Resumen(directo.codigo, true, menu)
            Canal.USSD_133 in c.canales -> menu
            else -> PasoCompra.CanalExterno(c.canales.first())
        }
    }
}
