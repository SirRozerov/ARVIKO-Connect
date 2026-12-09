package org.arviko.connect.core.catalog

/**
 * Cómo se contrata un plan o servicio (decisión de Roz, 9 dic 2026: «directo, con doble confirmación»).
 *
 * - Sin código directo comprobado en un móvil: se abre el menú oficial *133# y ARVIKO dice qué buscar.
 * - Con código comprobado: primero el RESUMEN de ARVIKO (plan, precio, SIM, «no se puede deshacer») y,
 *   solo si la persona lo acepta, se manda el código; ETECSA vuelve a pedir confirmación en su menú.
 * - Si no se vende por *133#, se indica el canal oficial (Transfermóvil, oficina…).
 *
 * No existe ningún paso que compre sin el resumen y sin la confirmación de ETECSA.
 */
sealed interface PasoCompra {
    data class Menu133(val codigoMenu: String, val buscar: String) : PasoCompra
    data class Resumen(val codigo: String) : PasoCompra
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
)

fun Plan.contratable() = Contratable(id, nombre, precio, canales, codigoDirecto, !verificado)
fun Servicio.contratable() = Contratable(id, nombre, precio, canales, codigoDirecto, !verificado)

object FlujoCompra {
    const val MENU_133 = "*133#"

    fun primerPaso(c: Contratable): PasoCompra {
        val directo = c.codigoDirecto
        return when {
            Canal.USSD_133 in c.canales && directo != null && directo.verificadoCampo -> PasoCompra.Resumen(directo.codigo)
            Canal.USSD_133 in c.canales -> PasoCompra.Menu133(MENU_133, c.nombre)
            else -> PasoCompra.CanalExterno(c.canales.first())
        }
    }
}
