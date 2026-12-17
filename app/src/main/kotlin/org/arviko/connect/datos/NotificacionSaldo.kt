package org.arviko.connect.datos

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.arviko.connect.R
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.telefonia.Sims
import org.arviko.connect.widget.DatosWidget
import org.arviko.connect.widget.WidgetSaldo

/**
 * Notificación fija y silenciosa con lo último guardado (saldo, bono y datos). Solo pinta lo que ya hay
 * en la base: nunca consulta a ETECSA. El «hace X» lo pone Android con setWhen, sin despertar la app.
 */
object NotificacionSaldo {
    const val ID = 7400
    private const val CANAL = "saldo_fijo"

    fun activa(c: Context) = c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE).getBoolean("notif_saldo", false)

    fun activar(c: Context, si: Boolean) {
        c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE).edit().putBoolean("notif_saldo", si).apply()
        if (si) actualizar(c) else NotificationManagerCompat.from(c).cancel(ID)
    }

    fun actualizar(c: Context) {
        if (!activa(c)) return
        val app = c.applicationContext
        CoroutineScope(Dispatchers.IO).launch { runCatching { pintar(app) } }
    }

    internal data class Contenido(val titulo: String, val texto: String, val cuandoMs: Long?)

    internal fun contenido(d: DatosWidget, cuandoMs: Long?): Contenido =
        Contenido("Saldo ${d.saldo} · Bono ${d.bono}", d.datos.ifEmpty { "Toca para abrir ARVIKO y consultar" }, cuandoMs)

    internal suspend fun pintar(c: Context) {
        if (!activa(c)) return
        val subId = Sims.elegida(c, Sims.lista(c))?.subId ?: -1
        val ultimas = BaseConnect.de(c).consultas().ultimas(subId).first().associateBy { it.tipo }
        val saldo = ultimas[TipoConsulta.SALDO.name]
        val bono = ultimas[TipoConsulta.BONO.name]
        val datos = ultimas[TipoConsulta.DATOS.name]
        val cuando = listOfNotNull(saldo?.fechaMs, bono?.fechaMs, datos?.fechaMs).maxOrNull()
        val d = WidgetSaldo.datos(saldo?.respuesta, bono?.respuesta, null, cuando, datosPlan = datos?.respuesta, datosPlanMs = datos?.fechaMs)
            .let { if (Preferencias.ocultarMontos(c)) WidgetSaldo.ocultarMontos(it) else it }
        mostrar(c, contenido(d, cuando))
    }

    private fun mostrar(c: Context, k: Contenido) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Último saldo guardado", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        }
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 4, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val publica = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("ARVIKO Connect").setContentText("Desbloquea para ver tu saldo").build()
        val b = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(k.titulo).setContentText(k.texto).setContentIntent(abrir)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publica)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        if (k.cuandoMs != null) b.setWhen(k.cuandoMs).setShowWhen(true) else b.setShowWhen(false)
        try { nm.notify(ID, b.build()) } catch (_: SecurityException) { }
    }
}
