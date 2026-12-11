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

/** Cambio de clave de transferencia: «*234*2*VIEJA*NUEVA#» (sin verificar en un móvil). */
fun codigoCambioClave(vieja: CharArray, nueva: CharArray): String? {
    val bien = { c: CharArray -> c.size in 4..8 && c.all { it.isDigit() } }
    if (!bien(vieja) || !bien(nueva)) return null
    return "*234*2*${String(vieja)}*${String(nueva)}#"
}

const val TRANSFERENCIA_VERIFICADA = false

/** Lo que ETECSA contestó a una transferencia, en palabras sencillas. */
data class ResultadoTransferencia(val exito: Boolean, val titulo: String, val detalle: String?, val respuesta: String,
    val comprobante: Comprobante? = null)

/** Lo único que lleva el comprobante para compartir: sin saldo restante y con el número tapado. */
data class Comprobante(val montoCentimos: Long, val destinoOculto: String, val cuandoMs: Long)

fun interpretarTransferencia(respuesta: String, montoCup: Long, numeroOculto: String): ResultadoTransferencia {
    val sms = ParserSms.leer(respuesta)
    val t = Normalizer.normalize(respuesta, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
    val saldo = sms.saldoCentimos?.let { "Tu saldo ahora: ${cup(it)} CUP" }
    return when {
        sms.tipo == ParserSms.Tipo.TRANSFERENCIA_ENVIADA ->
            ResultadoTransferencia(true, "Transferiste ${sms.importeCentimos?.let(::cup) ?: montoCup} CUP a $numeroOculto", saldo, respuesta,
                Comprobante(sms.importeCentimos ?: montoCup * 100, numeroOculto, System.currentTimeMillis()))
        sms.tipo == ParserSms.Tipo.TRANSFERENCIA_FALLIDA || "saldo insuficiente" in t ->
            ResultadoTransferencia(false, "No tienes saldo suficiente", saldo?.replace("ahora", "es de") ?: "Revisa tu saldo e inténtalo con menos.", respuesta)
        ("pin" in t || "clave" in t) && listOf("incorrect", "invalid", "erron", "no valid").any { it in t } ->
            ResultadoTransferencia(false, "El PIN no es correcto", "Revísalo. Si no tienes PIN, créalo primero.", respuesta)
        "bloque" in t -> ResultadoTransferencia(false, "Las transferencias están bloqueadas", "ETECSA dice:", respuesta)
        else -> ResultadoTransferencia(false, "ETECSA respondió", "Lee su respuesta. ARVIKO no vuelve a intentarlo solo.", respuesta)
    }
}

/** Recarga con tarjeta: *662*CÓDIGO# (plantilla del catálogo). Solo cifras. SIN VERIFICAR en campo. */
fun codigoRecarga(codigo: CharArray): String? {
    if (codigo.size !in 10..20 || codigo.any { !it.isDigit() }) return null
    return "*662*${String(codigo)}#"
}

fun interpretarRecarga(respuesta: String): ResultadoTransferencia {
    val sms = ParserSms.leer(respuesta)
    val t = Normalizer.normalize(respuesta, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
    return when {
        listOf("invalid", "incorrect", "no valid", "utilizad", "usad").any { it in t } ->
            ResultadoTransferencia(false, "ETECSA no aceptó el código", "Revisa las cifras de la tarjeta.", respuesta)
        "monto de recarga permitido" in t || "puede recargar" in t ->
            ResultadoTransferencia(false, "Ya llegaste al tope de recarga", "ETECSA dice:", respuesta)
        sms.tipo == ParserSms.Tipo.RECARGA || "recarga" in t && ("exito" in t || "satisfactori" in t || "ha recibido" in t) ->
            ResultadoTransferencia(true, sms.importeCentimos?.let { "Recargaste ${cup(it)} CUP" } ?: "Recarga hecha",
                sms.saldoCentimos?.let { "Tu saldo ahora: ${cup(it)} CUP" }, respuesta)
        else -> ResultadoTransferencia(false, "ETECSA respondió", "Lee su respuesta. ARVIKO no vuelve a intentarlo solo.", respuesta)
    }
}

/**
 * Adelanta Saldo de ETECSA. Comprobado por Roz (9 dic): *234*3*1# abre «Inserte la cantidad a solicitar
 * (25 o 50)» con CANCELAR/ENVIAR. El resultado final y el costo NO están comprobados: los dice ETECSA.
 * El código con la cantidad dentro (*234*3*1*25#) queda apagado hasta probarlo en un teléfono.
 */
const val ADELANTO_ENCADENADO = false
val ADELANTO_CANTIDADES = listOf(25, 50)

fun codigoAdelanto(cup: Int, encadenado: Boolean = ADELANTO_ENCADENADO): String? {
    if (cup !in ADELANTO_CANTIDADES) return null
    return if (encadenado) "*234*3*1*$cup#" else "*234*3*1#"
}
