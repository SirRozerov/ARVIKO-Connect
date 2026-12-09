package org.arviko.connect.core.parser

import java.text.Normalizer
import java.time.LocalDate

/**
 * Lectura tolerante de los SMS de ETECSA, ajustada con textos reales (9 dic 2026). Nunca falla: si no
 * entiende un mensaje, lo deja como OTRO con su texto tal cual. Tolera tildes, mayúsculas, espacios
 * que faltan y decimales con punto o coma.
 */
object ParserSms {
    /** Remitentes de ETECSA que se aceptan (sin mayúsculas ni espacios). Por confirmar con más capturas. */
    val REMITENTES = setOf("cubacel", "etecsa", "cubacel.", "nauta", "transfermovil", "pagoxmovil")

    enum class Tipo(val titulo: String) {
        TRANSFERENCIA_ENVIADA("Transferencia enviada"), TRANSFERENCIA_RECIBIDA("Transferencia recibida"),
        TRANSFERENCIA_FALLIDA("Transferencia fallida"), COMPRA("Plan comprado"), TOPE_RECARGA("Tope de recarga"),
        RECARGA("Recarga"), AVISO("Aviso"), PROMO("Promoción"), SALDO("Saldo"), OTRO("Mensaje")
    }

    data class SmsEtecsa(
        val tipo: Tipo,
        /** Importe del movimiento (transferido, recibido, descontado o tope). */
        val importeCentimos: Long?,
        /** Saldo principal tras el movimiento, si el SMS lo dice. */
        val saldoCentimos: Long?,
        /** Nombre del plan comprado, p. ej. «Plan 6GB+60MIN+70SMS». */
        val plan: String?,
        /** Fecha que trae: desde cuándo se puede recargar, o cuándo vence un plan. */
        val fecha: LocalDate?,
        val texto: String,
    ) {
        /** Las promociones no se enseñan. */
        val mostrar: Boolean get() = tipo != Tipo.PROMO
    }

    fun esDeEtecsa(remitente: String?): Boolean =
        remitente != null && remitente.lowercase().replace(" ", "") in REMITENTES

    private fun normal(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

    private const val NUM = """(\d{1,7}(?:[.,]\d{1,2})?)"""
    private val transferido = Regex("""ha transferido\s*$NUM\s*cup""")
    private val recibido = Regex("""ha recibido\s*$NUM\s*cup""")
    private val saldo = Regex("""saldo (?:principal|actual)[:\s]*$NUM\s*cup""")
    private val tieneSolo = Regex("""tiene solo\s*$NUM\s*cup""")
    private val descontado = Regex("""se desconto\s*$NUM\s*cup""")
    private val plan = Regex("""se ha comprado\s+(plan\s+[^\s,]+)""")
    private val tope = Regex("""\(\s*$NUM\s*cup\s*\)""")
    private val fecha = Regex("""(\d{1,2})-(\d{1,2})-(\d{4}|\d{2})\b""")
    private val dinero = Regex("""$NUM\s*cup""")

    private fun centimos(s: String?): Long? = s?.replace(',', '.')?.toBigDecimalOrNull()?.movePointRight(2)?.let { runCatching { it.setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }.getOrNull() }
    private fun Regex.valor(t: String) = centimos(find(t)?.groupValues?.get(1))

    /** dd-mm-aa o dd-mm-aaaa; «aa» se lee como 20aa. Las fechas aaaa-mm-dd (vigencia de la línea) no se usan. */
    private fun primeraFecha(t: String): LocalDate? = fecha.find(t)?.let { m ->
        val (d, mes, a) = m.destructured
        runCatching { LocalDate.of(if (a.length == 2) 2000 + a.toInt() else a.toInt(), mes.toInt(), d.toInt()) }.getOrNull()
    }

    /** Nunca lanza: un SMS raro queda como «Mensaje» sin datos. */
    fun leer(texto: String): SmsEtecsa = try { leerSinProteger(texto) } catch (e: RuntimeException) { SmsEtecsa(Tipo.OTRO, null, null, null, null, texto) }

    private fun leerSinProteger(texto: String): SmsEtecsa {
        val t = normal(texto)
        val tipo = when {
            t.startsWith("etecsa promo") || "promocion" in t.take(40) || "promo internacional" in t -> Tipo.PROMO
            "transferencia de saldo fallida" in t || ("transferencia" in t && "fallid" in t) -> Tipo.TRANSFERENCIA_FALLIDA
            "ha transferido" in t -> Tipo.TRANSFERENCIA_ENVIADA
            "ha recibido" in t && "cup" in t -> Tipo.TRANSFERENCIA_RECIBIDA
            "se ha comprado" in t -> Tipo.COMPRA
            "monto de recarga permitido" in t || "puede recargar" in t -> Tipo.TOPE_RECARGA
            "alerta" in t || "vence el" in t || "ha consumido" in t -> Tipo.AVISO
            "recarg" in t -> Tipo.RECARGA
            "saldo" in t -> Tipo.SALDO
            else -> Tipo.OTRO
        }
        val importe = when (tipo) {
            Tipo.TRANSFERENCIA_ENVIADA -> transferido.valor(t)
            Tipo.TRANSFERENCIA_RECIBIDA -> recibido.valor(t)
            Tipo.COMPRA -> descontado.valor(t)
            Tipo.TOPE_RECARGA -> tope.valor(t)
            Tipo.TRANSFERENCIA_FALLIDA, Tipo.PROMO, Tipo.AVISO -> null
            else -> dinero.valor(t)
        }
        val saldoTras = saldo.valor(t) ?: if (tipo == Tipo.TRANSFERENCIA_FALLIDA) tieneSolo.valor(t) else null
        val nombrePlan = if (tipo == Tipo.COMPRA) plan.find(t)?.let { m ->
            // Recupera las mayúsculas del original (misma posición: normal() no cambia longitudes sin tildes).
            texto.trim().substring(0).let { o -> Regex("""(?i)plan\s+[^\s,]+""").findAll(o).map { it.value }.firstOrNull { it.lowercase() == m.groupValues[1] } ?: m.groupValues[1] }
        } else null
        val f = if (tipo == Tipo.TOPE_RECARGA || tipo == Tipo.AVISO) primeraFecha(t) else null
        return SmsEtecsa(tipo, importe, saldoTras, nombrePlan, f, texto.trim())
    }

    /** Quita repetidos (ETECSA a veces manda el mismo SMS dos veces). Conserva el primero. */
    fun <T> sinRepetidos(lista: List<T>, texto: (T) -> String): List<T> =
        lista.distinctBy { normal(texto(it)).replace(Regex("\\s+"), " ").trim() }
}
