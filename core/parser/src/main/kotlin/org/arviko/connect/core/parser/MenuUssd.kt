package org.arviko.connect.core.parser

/**
 * Lector de los menús y confirmaciones del *133# de ETECSA (textos vistos en capturas del 9 dic 2026).
 * ARVIKO no navega el menú solo: esto sirve para reconocer en qué pantalla está la persona.
 */
object MenuUssd {
    data class Opcion(val tecla: Int, val texto: String)

    sealed interface Pantalla {
        data class Menu(val titulo: String?, val opciones: List<Opcion>) : Pantalla
        /** «¿Desea comprar…? Marque 1 para confirmar.» */
        data class Confirmacion(val pregunta: String, val tecla: Int, val precio: Long?) : Pantalla
        data class Otra(val texto: String) : Pantalla
    }

    private val OPCION = Regex("""^\s*(\d)\s*[-.):]?\s+(.+?)\s*$""")
    private val CONFIRMAR = Regex("""Marque\s+(\d)\s+para\s+confirmar""", RegexOption.IGNORE_CASE)
    private val PRECIO = Regex("""x\s*(\d+)(?:[.,](\d{1,2}))?""", RegexOption.IGNORE_CASE)

    fun leer(texto: String): Pantalla {
        CONFIRMAR.find(texto)?.let { m ->
            return Pantalla.Confirmacion(texto.trim(), m.groupValues[1].toInt(), precioCentimos(texto))
        }
        val lineas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val opciones = lineas.mapNotNull { l -> OPCION.find(l)?.let { Opcion(it.groupValues[1].toInt(), it.groupValues[2]) } }
        if (opciones.size >= 2) {
            val titulo = lineas.firstOrNull { OPCION.find(it) == null }
            return Pantalla.Menu(titulo, opciones)
        }
        return Pantalla.Otra(texto)
    }

    /** «4GB +35min +40SMS x 240.00» → 24000. */
    fun precioCentimos(texto: String): Long? = PRECIO.findAll(texto).lastOrNull()?.let { m ->
        m.groupValues[1].toLong() * 100 + (m.groupValues[2].ifEmpty { "0" }.padEnd(2, '0').toLong())
    }
}
