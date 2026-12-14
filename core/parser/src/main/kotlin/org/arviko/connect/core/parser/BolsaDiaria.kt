package org.arviko.connect.core.parser

/** «Diaria: 200 MB no activos» en la respuesta de *222*328#. */
data class BolsaDiaria(val bytes: Long, val activa: Boolean, val horas: Int? = null)

// Visto en un teléfono (11 dic 2026): «no activos» = comprada y aún sin usar. Sin plan diario la línea no sale.
// En uso (11 dic 2026): «Diaria: 200 MB validos 24 horas».
private val DIARIA = Regex("""\bDiaria\s*:\s*(\d+(?:[.,]\d+)?)\s*(GB|MB)\b([^.;\n]*)""", RegexOption.IGNORE_CASE)
private val HORAS = Regex("""v[aá]lid[oa]s?\s+(?:por\s+)?(\d{1,3})\s+horas?""", RegexOption.IGNORE_CASE)
private val NO_ACTIVOS = Regex("""^\s*no\s+activ""", RegexOption.IGNORE_CASE)

fun bolsaDiaria(respuesta: String?): BolsaDiaria? {
    val m = DIARIA.find(respuesta ?: return null) ?: return null
    val numero = m.groupValues[1].replace(',', '.').toBigDecimalOrNull() ?: return null
    val factor = if (m.groupValues[2].equals("GB", true)) 1024L * 1024 * 1024 else 1024L * 1024
    val resto = m.groupValues[3]
    return BolsaDiaria(numero.multiply(factor.toBigDecimal()).toLong(), !NO_ACTIVOS.containsMatchIn(resto),
        HORAS.find(resto)?.groupValues?.get(1)?.toIntOrNull())
}
