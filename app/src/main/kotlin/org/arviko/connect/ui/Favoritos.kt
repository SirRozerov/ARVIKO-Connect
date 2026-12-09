package org.arviko.connect.ui

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import org.arviko.connect.MainActivity
import org.arviko.connect.R
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.model.TipoConsulta

/**
 * Favoritos: consultas y planes a un toque, en Inicio y como atajos del icono de la app.
 * Un atajo solo abre ARVIKO: la consulta sale cuando la persona lo toca y un plan siempre pasa
 * por el resumen y la confirmación de ETECSA. Nada se manda en segundo plano.
 */
object Favoritos {
    const val EXTRA = "org.arviko.connect.FAVORITO"
    private const val MAX_ATAJOS = 4

    /** Consultas que se pueden fijar, con su nombre. */
    val CONSULTAS = listOf(
        TipoConsulta.SALDO to "Saldo", TipoConsulta.BONO to "Bono", TipoConsulta.DATOS to "Datos",
        TipoConsulta.VOZ to "Minutos", TipoConsulta.SMS to "SMS", TipoConsulta.PROXIMA_RECARGA to "Fecha de recarga",
    )

    /** El favorito que llega de un atajo, para que Inicio lo atienda. */
    var pendiente by mutableStateOf<String?>(null)

    /** La lista cambia: Inicio y Comprar se repintan. */
    var version by mutableStateOf(0); private set

    private fun prefs(c: Context) = c.getSharedPreferences("favoritos", Context.MODE_PRIVATE)

    fun lista(c: Context): List<String> = prefs(c).getString("lista", "").orEmpty().split(',').filter { valido(it) }

    fun contiene(c: Context, id: String) = id in lista(c)

    fun alternar(c: Context, id: String) {
        require(valido(id))
        val l = lista(c).toMutableList().apply { if (!remove(id)) add(id) }
        prefs(c).edit().putString("lista", l.joinToString(",")).apply()
        version++
        actualizarAtajos(c)
    }

    fun deConsulta(t: TipoConsulta) = "c:${t.name}"
    fun dePlan(id: String) = "p:$id"

    fun consulta(id: String): TipoConsulta? = id.removePrefix("c:").takeIf { id.startsWith("c:") }
        ?.let { n -> TipoConsulta.entries.firstOrNull { it.name == n } }

    fun plan(id: String): String? = id.removePrefix("p:").takeIf { id.startsWith("p:") }

    /** Solo ids conocidos: así un atajo o unas preferencias raras no pueden pedir nada fuera del catálogo. */
    fun valido(id: String): Boolean = consulta(id)?.let { t -> CONSULTAS.any { it.first == t } }
        ?: plan(id)?.let { p -> CargadorCatalogo.incluido().planes.any { it.id == p } } ?: false

    fun nombre(id: String): String = consulta(id)?.let { t -> CONSULTAS.first { it.first == t }.second }
        ?: plan(id)?.let { p -> CargadorCatalogo.incluido().planes.firstOrNull { it.id == p }?.nombre } ?: id

    fun actualizarAtajos(c: Context) = runCatching {
        val atajos = lista(c).take(MAX_ATAJOS).mapIndexed { i, id ->
            ShortcutInfoCompat.Builder(c, "fav-$id")
                .setShortLabel(nombre(id))
                .setLongLabel(if (plan(id) != null) "Comprar ${nombre(id)}" else "Consultar ${nombre(id).lowercase()}")
                .setIcon(IconCompat.createWithResource(c, R.mipmap.ic_launcher))
                .setIntent(Intent(c, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(EXTRA, id)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                .setRank(i)
                .build()
        }
        ShortcutManagerCompat.setDynamicShortcuts(c, atajos)
    }

    /** Desde la actividad: guarda el favorito del atajo (si es válido) para atenderlo. */
    fun recibir(i: Intent?) {
        val id = i?.getStringExtra(EXTRA) ?: return
        if (valido(id)) pendiente = id
        i.removeExtra(EXTRA)
    }
}
