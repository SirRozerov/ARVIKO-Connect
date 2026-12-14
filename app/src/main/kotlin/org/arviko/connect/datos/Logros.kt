package org.arviko.connect.datos

import android.content.Context
import android.widget.Toast

/** Pequeños logros que solo viven en este teléfono: sin servidor, sin datos personales, solo la fecha. */
enum class Logro(val titulo: String, val detalle: String) {
    PRIMERA_CONSULTA("Primer vistazo", "Consultaste tu saldo con ARVIKO"),
    PRIMERA_RECARGA("Primera recarga anotada", "ARVIKO vio tu primera recarga"),
    PRIMERA_COMPRA("Primer plan", "Compraste un plan desde ARVIKO"),
    PRIMERA_TRANSFERENCIA("Buen amigo", "Enviaste saldo a otro número"),
    PRIMERA_NAUTA("A navegar", "Entraste en Nauta desde ARVIKO"),
    UNA_SEMANA("Una semana juntos", "Llevas 7 días usando Connect"),
    CURIOSO("Curioso", "Hiciste 10 consultas con ARVIKO"),
    PRECAVIDO("Precavido", "Guardaste una copia de seguridad"),
    MENSAJERO("Buen mensajero", "Compartiste una tarjeta de ARVIKO"),
    PUNTUAL("Puntual", "Activaste el recordatorio de recarga"),
}

object Logros {
    const val ARCHIVO = "logros"
    private const val PRIMER_USO = "primer_uso_ms"
    private const val SEMANA_MS = 7 * 24 * 3600_000L

    private fun prefs(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun cuando(c: Context, l: Logro): Long? = prefs(c).getLong(l.name, 0L).takeIf { it > 0 }

    fun conseguidos(c: Context): Map<Logro, Long> = Logro.entries.mapNotNull { l -> cuando(c, l)?.let { l to it } }.toMap()

    /** Lo apunta si es nuevo y avisa con un mensaje corto. Devuelve si era nuevo. */
    fun conseguir(c: Context, l: Logro, ahora: Long = System.currentTimeMillis(), avisar: Boolean = true): Boolean {
        if (cuando(c, l) != null) return false
        prefs(c).edit().putLong(l.name, ahora).apply()
        if (avisar) runCatching { Toast.makeText(c.applicationContext, "🏅 Logro: ${l.titulo}", Toast.LENGTH_SHORT).show() }
        return true
    }

    const val CONSULTAS_CURIOSO = 10

    fun contarConsulta(c: Context) {
        val n = prefs(c).getInt("consultas", 0) + 1
        prefs(c).edit().putInt("consultas", n).apply()
        if (n >= CONSULTAS_CURIOSO) conseguir(c, Logro.CURIOSO)
    }

    /** Al abrir la app: apunta el primer día y, pasada una semana, da el logro. */
    fun alAbrir(c: Context, ahora: Long = System.currentTimeMillis()) {
        val p = prefs(c)
        val primero = p.getLong(PRIMER_USO, 0L)
        if (primero == 0L || primero > ahora) { p.edit().putLong(PRIMER_USO, ahora).apply(); return }
        if (cumpleSemana(primero, ahora)) conseguir(c, Logro.UNA_SEMANA, ahora)
    }

    fun cumpleSemana(primero: Long, ahora: Long) = primero > 0 && ahora - primero >= SEMANA_MS
}
