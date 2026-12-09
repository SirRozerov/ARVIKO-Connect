package org.arviko.connect.core.parser

/**
 * Lectura PROVISIONAL y tolerante de los SMS de ETECSA. Nunca falla: si no entiende un mensaje,
 * lo deja como OTRO con su texto tal cual. Se afinará con mensajes reales.
 */
object ParserSms {
    /** Remitentes de ETECSA que se aceptan (comparación sin mayúsculas ni espacios). Por confirmar. */
    val REMITENTES = setOf("cubacel", "etecsa", "cubacel.", "nauta", "transfermovil", "pagoxmovil")

    enum class Tipo(val titulo: String) {
        RECARGA("Recarga"), PLAN("Plan o paquete"), TRANSFERENCIA("Transferencia"), SALDO("Saldo"), AVISO("Aviso"), OTRO("Mensaje")
    }

    data class SmsEtecsa(val tipo: Tipo, val importeCentimos: Long?, val datos: String?, val texto: String)

    fun esDeEtecsa(remitente: String?): Boolean =
        remitente != null && remitente.lowercase().replace(" ", "") in REMITENTES

    private val dinero = Regex("""(\d{1,6}(?:[.,]\d{1,2})?)\s*(?:CUP|pesos)""", RegexOption.IGNORE_CASE)
    private val volumen = Regex("""(\d{1,5}(?:[.,]\d{1,2})?)\s*(GB|MB)""", RegexOption.IGNORE_CASE)

    fun leer(texto: String): SmsEtecsa {
        val t = texto.lowercase()
        val tipo = when {
            "recarg" in t -> Tipo.RECARGA
            "transfer" in t -> Tipo.TRANSFERENCIA
            listOf("plan", "paquete", "bolsa", "activad", "compra").any { it in t } -> Tipo.PLAN
            "saldo" in t -> Tipo.SALDO
            listOf("vence", "venc", "expira", "agotad").any { it in t } -> Tipo.AVISO
            else -> Tipo.OTRO
        }
        val importe = dinero.find(texto)?.groupValues?.get(1)?.replace(',', '.')?.toBigDecimalOrNull()
            ?.movePointRight(2)?.toLong()
        val datos = volumen.find(texto)?.let { "${it.groupValues[1]} ${it.groupValues[2].uppercase()}" }
        return SmsEtecsa(tipo, importe, datos, texto.trim())
    }
}
