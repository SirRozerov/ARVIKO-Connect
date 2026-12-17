package org.arviko.connect.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Bloques de Inicio que se pueden mover o esconder. El del saldo va siempre arriba y no está aquí. */
enum class BloqueInicio(val titulo: String) {
    RESUMEN("Resumen del mes"),
    ALCANCE("¿Qué me alcanza?"),
    ACCESOS("Accesos rápidos"),
    FAVORITOS("Tus favoritos"),
    NAUTA("Nauta"),
    PROXIMOS("Próximos días"),
}

object BloquesInicio {
    var version by mutableIntStateOf(0); private set

    private fun p(c: Context) = c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE)

    /** Orden guardado; los bloques nuevos de versiones futuras se añaden al final. */
    fun orden(c: Context): List<BloqueInicio> = ordenDe(p(c).getString("orden_inicio", null))

    internal fun ordenDe(guardado: String?): List<BloqueInicio> {
        val leidos = guardado.orEmpty().split(',').mapNotNull { n -> BloqueInicio.entries.firstOrNull { it.name == n } }.distinct()
        return leidos + BloqueInicio.entries.filter { it !in leidos }
    }

    fun ocultos(c: Context): Set<BloqueInicio> = p(c).getString("ocultos_inicio", "").orEmpty().split(',')
        .mapNotNull { n -> BloqueInicio.entries.firstOrNull { it.name == n } }.toSet()

    fun visibles(c: Context): List<BloqueInicio> = ocultos(c).let { o -> orden(c).filter { it !in o } }

    fun mover(c: Context, b: BloqueInicio, paso: Int) {
        val l = orden(c).toMutableList()
        val i = l.indexOf(b)
        val j = (i + paso).coerceIn(l.indices)
        if (i == j) return
        l.removeAt(i); l.add(j, b)
        p(c).edit().putString("orden_inicio", l.joinToString(",") { it.name }).apply(); version++
    }

    fun mostrar(c: Context, b: BloqueInicio, si: Boolean) {
        val o = ocultos(c).let { if (si) it - b else it + b }
        p(c).edit().putString("ocultos_inicio", o.joinToString(",") { it.name }).apply(); version++
    }

    fun restablecer(c: Context) { p(c).edit().remove("orden_inicio").remove("ocultos_inicio").apply(); version++ }
}
