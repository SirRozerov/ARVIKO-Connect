package org.arviko.connect.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Una sesión Nauta en este teléfono: alias de la cuenta y tiempos. Nunca usuario ni contraseña. */
data class SesionPasada(val alias: String, val inicioMs: Long, val finMs: Long) {
    val minutos: Long get() = ((finMs - inicioMs) / 60_000).coerceIn(0, MAX_MINUTOS)

    companion object {
        // Un contador manual olvidado encendido no debe inflar el mes: una sesión cuenta como mucho 24 h.
        const val MAX_MINUTOS = 24 * 60L
    }
}

object HistorialNauta {
    const val ARCHIVO = "historial_nauta"
    private const val CLAVE = "sesiones"
    private const val MAXIMO = 500

    private fun prefs(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    /** Sube con cada cambio: la pantalla Nauta vuelve a leer el historial. */
    var version by androidx.compose.runtime.mutableIntStateOf(0)

    fun lista(c: Context): List<SesionPasada> = deJson(prefs(c).getString(CLAVE, null))

    @Synchronized
    fun anotar(c: Context, s: SesionPasada) {
        if (s.finMs <= s.inicioMs) return
        val todas = (lista(c).filter { it.inicioMs != s.inicioMs } + s).sortedBy { it.inicioMs }.takeLast(MAXIMO)
        prefs(c).edit().putString(CLAVE, aJson(todas)).apply()
        version++
    }

    @Synchronized
    fun anadir(c: Context, nuevas: List<SesionPasada>): Int {
        val ya = lista(c)
        val inicios = ya.map { it.inicioMs }.toSet()
        val faltan = nuevas.filter { it.finMs > it.inicioMs && it.inicioMs !in inicios }
        if (faltan.isNotEmpty()) { prefs(c).edit().putString(CLAVE, aJson((ya + faltan).sortedBy { it.inicioMs }.takeLast(MAXIMO))).apply(); version++ }
        return faltan.size
    }

    fun aJson(l: List<SesionPasada>): String = JSONArray(l.map { JSONObject().put("alias", it.alias).put("inicio", it.inicioMs).put("fin", it.finMs) }).toString()

    fun deJson(texto: String?): List<SesionPasada> {
        val a = runCatching { JSONArray(texto ?: return emptyList()) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val ini = o.optLong("inicio", -1); val fin = o.optLong("fin", -1)
            if (ini <= 0 || fin <= ini) null else SesionPasada(o.optString("alias").take(40), ini, fin)
        }
    }

    /** Minutos por mes (los últimos [meses], del más viejo al actual); la sesión cuenta en el mes en que empezó. */
    fun minutosPorMes(l: List<SesionPasada>, hoy: YearMonth, meses: Int = 6, zona: ZoneId = ZoneId.systemDefault()): List<Pair<YearMonth, Long>> {
        val porMes = l.groupBy { YearMonth.from(Instant.ofEpochMilli(it.inicioMs).atZone(zona)) }.mapValues { (_, v) -> v.sumOf { it.minutos } }
        return (meses - 1 downTo 0).map { hoy.minusMonths(it.toLong()) }.map { it to (porMes[it] ?: 0L) }
    }
}
