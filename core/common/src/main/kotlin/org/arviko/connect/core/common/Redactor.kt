package org.arviko.connect.core.common

/**
 * Quita secretos de cualquier texto antes de guardarlo (RS-05, 03-modelo-datos §5).
 *
 * - Cada secreto usado en la operación (PIN, código de recarga) se sustituye por «••••».
 * - Los números móviles cubanos se enmascaran.
 */
object Redactor {
    const val OCULTO = "••••"
    private val NUMERO_MOVIL = Regex("""(?<!\d)(?:\+?53)?([56]\d{7})(?!\d)""")

    fun redactar(texto: String, secretos: Collection<CharSequence> = emptyList()): String {
        var resultado = texto
        // Primero los secretos más largos, para no dejar trozos de uno que contenga a otro.
        secretos.map { it.toString() }.filter { it.isNotEmpty() }.sortedByDescending { it.length }
            .forEach { resultado = resultado.replace(it, OCULTO) }
        return NUMERO_MOVIL.replace(resultado) { NumeroCubacel.enmascarar(it.groupValues[1]) }
    }
}
