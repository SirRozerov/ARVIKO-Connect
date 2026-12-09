package org.arviko.connect.ui

import org.arviko.connect.core.parser.ParserSms
import java.text.Normalizer

/**
 * Código de transferencia de saldo de ETECSA: *234*1*NÚMERO*PIN*MONTO#.
 * SIN VERIFICAR en campo hasta que Roz lo pruebe. Solo cifras: nada de * o # metidos a mano.
 */
fun codigoTransferencia(numero: String, pin: CharArray, montoCup: Long): String? {
    if (!Regex("[56]\\d{7}").matches(numero)) return null
    if (pin.size !in 4..8 || pin.any { !it.isDigit() }) return null
    if (montoCup !in 1..100_000) return null
    return "*234*1*$numero*${String(pin)}*$montoCup#"
}

const val TRANSFERENCIA_VERIFICADA = false

/** Lo que ETECSA contestó a una transferencia, en palabras sencillas. */
data class ResultadoTransferencia(val exito: Boolean, val titulo: String, val detalle: String?, val respuesta: String)

fun interpretarTransferencia(respuesta: String, montoCup: Long, numeroOculto: String): ResultadoTransferencia {
    val sms = ParserSms.leer(respuesta)
    val t = Normalizer.normalize(respuesta, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
    val saldo = sms.saldoCentimos?.let { "Tu saldo ahora: ${cup(it)} CUP" }
    return when {
        sms.tipo == ParserSms.Tipo.TRANSFERENCIA_ENVIADA ->
            ResultadoTransferencia(true, "Transferiste ${sms.importeCentimos?.let(::cup) ?: montoCup} CUP a $numeroOculto", saldo, respuesta)
        sms.tipo == ParserSms.Tipo.TRANSFERENCIA_FALLIDA || "saldo insuficiente" in t ->
            ResultadoTransferencia(false, "No tienes saldo suficiente", saldo?.replace("ahora", "es de") ?: "Revisa tu saldo e inténtalo con menos.", respuesta)
        ("pin" in t || "clave" in t) && listOf("incorrect", "invalid", "erron", "no valid").any { it in t } ->
            ResultadoTransferencia(false, "El PIN no es correcto", "Revísalo. Si no tienes PIN, créalo primero.", respuesta)
        "bloque" in t -> ResultadoTransferencia(false, "Las transferencias están bloqueadas", "ETECSA dice:", respuesta)
        else -> ResultadoTransferencia(false, "ETECSA respondió", "Lee su respuesta. ARVIKO no vuelve a intentarlo solo.", respuesta)
    }
}
