package org.arviko.connect.core.parser

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * ¿Cuándo se puede volver a recargar? ETECSA limita las recargas nacionales (Transfermóvil…) a un
 * tope al mes (360 CUP en diciembre de 2026). Al llegar al tope, *222*732# responde, por ejemplo:
 * «Ud ha alcanzado el monto de recarga permitido de 360 CUP. Puede recargar posterior al dia 27-12-26».
 */
sealed interface EstadoRecarga {
    /** Se puede recargar ya. [restanteCup] solo si se conoce (cálculo local). */
    data class Disponible(val restanteCup: Long? = null, val estimado: Boolean) : EstadoRecarga

    /**
     * Tope alcanzado: se podrá recargar DESPUÉS de [posteriorA] (es decir, desde el día siguiente).
     * [estimado] = calculado en el teléfono, no dicho por ETECSA.
     */
    data class Bloqueada(val posteriorA: LocalDate, val estimado: Boolean) : EstadoRecarga {
        val desde: LocalDate get() = posteriorA.plusDays(1)
        fun diasQueFaltan(hoy: LocalDate): Long = ChronoUnit.DAYS.between(hoy, desde).coerceAtLeast(0)
    }

    /** ETECSA respondió algo que no sabemos leer: se enseña el texto tal cual. */
    data class SinInterpretar(val respuestaCruda: String) : EstadoRecarga
}

/** Una recarga nacional apuntada (automática o a mano). */
data class Recarga(val fecha: LocalDate, val importeCup: Long)

object ParserRecarga {
    private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
        "septiembre", "octubre", "noviembre", "diciembre")
    private val NUMERICA = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{4}|\d{2})\b""")
    private val CON_MES = Regex("""\b(\d{1,2})\s+de\s+(${MESES.joinToString("|")}|setiembre)(?:\s+(?:de|del)\s+(\d{4}))?""", RegexOption.IGNORE_CASE)

    /**
     * Lee la respuesta de *222*732#. Sin fecha no se adivina nada (aún no hay muestra de la respuesta
     * cuando no se ha llegado al tope): se devuelve sin interpretar y la app enseña el texto.
     */
/** Nunca lanza: una respuesta rara (cifras enormes, fechas imposibles) queda sin interpretar. */
    fun parsear(respuesta: String, hoy: LocalDate): EstadoRecarga = try { parsearSinProteger(respuesta, hoy) } catch (e: RuntimeException) { EstadoRecarga.SinInterpretar(respuesta) }

    private fun parsearSinProteger(respuesta: String, hoy: LocalDate): EstadoRecarga {
        val fecha = fecha(respuesta, hoy)
        return when {
            fecha != null && !fecha.isBefore(hoy) -> EstadoRecarga.Bloqueada(fecha, estimado = false)
            fecha != null -> EstadoRecarga.Disponible(estimado = false)
            else -> EstadoRecarga.SinInterpretar(respuesta)
        }
    }

    /** Primera fecha del texto: «27-12-26», «27/12/2026» o «27 de diciembre [de 2026]». */
    fun fecha(texto: String, hoy: LocalDate): LocalDate? {
        NUMERICA.find(texto)?.let { m ->
            val (d, mes, a) = m.destructured
            val anio = if (a.length == 2) 2000 + a.toInt() else a.toInt()
            return crear(anio, mes.toInt(), d.toInt())
        }
        CON_MES.find(texto)?.let { m ->
            val nombre = m.groupValues[2].lowercase().replace("setiembre", "septiembre")
            val mes = MESES.indexOf(nombre) + 1
            val dia = m.groupValues[1].toInt()
            val anio = m.groupValues[3].toIntOrNull()
                ?: hoy.year.let { y -> if (crear(y, mes, dia)?.isBefore(hoy.minusMonths(6)) == true) y + 1 else y }
            return crear(anio, mes, dia)
        }
        return null
    }

    private fun crear(a: Int, m: Int, d: Int) = runCatching { LocalDate.of(a, m, d) }.getOrNull()
}

/**
 * Respaldo cuando no hay respuesta de ETECSA: cálculo en el teléfono con las recargas apuntadas.
 * La ventana empieza con la primera recarga y dura [dias] días; si en ella se llegó al [topeCup],
 * se podrá recargar de nuevo cuando acabe. Siempre se muestra como «estimado».
 */
object EstimadorRecarga {
    fun estimar(recargas: List<Recarga>, hoy: LocalDate, topeCup: Long = 360, dias: Long = 30): EstadoRecarga {
        var inicio: LocalDate? = null
        var suma = 0L
        for (r in recargas.filter { !it.fecha.isAfter(hoy) }.sortedBy { it.fecha }) {
            if (inicio == null || !r.fecha.isBefore(inicio.plusDays(dias))) { inicio = r.fecha; suma = 0 }
            suma += r.importeCup
        }
        val fin = inicio?.plusDays(dias)
        if (inicio == null || fin == null || !hoy.isBefore(fin)) return EstadoRecarga.Disponible(topeCup, estimado = true)
        return if (suma >= topeCup) EstadoRecarga.Bloqueada(fin.minusDays(1), estimado = true)
        else EstadoRecarga.Disponible(topeCup - suma, estimado = true)
    }
}
