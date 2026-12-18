package org.arviko.connect.nauta

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.arviko.connect.R

/**
 * «Aviso de tiempo» de la sesión Nauta: una alarma (AlarmManager, sin servicio ni ventanas flotantes)
 * que avisa con una notificación y, si la persona lo pidió, cierra la sesión sola.
 */
object AvisoNauta {
    private const val CANAL = "aviso_nauta"
    private const val ID = 7302
    private fun prefs(c: Context) = c.getSharedPreferences("aviso_nauta", Context.MODE_PRIVATE)

    /** Cuándo suena (ms de reloj) y si cierra sola; null si no hay aviso. */
    fun actual(c: Context): Pair<Long, Boolean>? = prefs(c).getLong("cuando", 0L).takeIf { it > System.currentTimeMillis() }
        ?.let { it to prefs(c).getBoolean("cerrar", false) }

    private fun intento(c: Context) = PendingIntent.getBroadcast(c, 6, Intent(c, AvisoNautaReceptor::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun programar(c: Context, minutos: Int, cerrarSola: Boolean, ahora: Long = System.currentTimeMillis()) =
        poner(c, ahora + minutos * 60_000L, minutos, null, cerrarSola)

    /** A una hora del reloj (la próxima vez que dé esa hora, hoy o mañana). */
    fun programarALa(c: Context, hora: Int, minuto: Int, cerrarSola: Boolean, ahora: Long = System.currentTimeMillis()) =
        poner(c, proximaHora(ahora, hora, minuto), 0, "%02d:%02d".format(hora, minuto), cerrarSola)

    private fun poner(c: Context, cuando: Long, minutos: Int, hora: String?, cerrarSola: Boolean) {
        prefs(c).edit().putLong("cuando", cuando).putInt("minutos", minutos).putString("hora", hora).putBoolean("cerrar", cerrarSola).apply()
        // Inexacta a propósito: no pide el permiso de alarmas exactas; Android la lanza con unos segundos de margen.
        c.getSystemService(AlarmManager::class.java)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, intento(c))
    }

    /** Si esa hora ya pasó hoy (o es justo ahora), la de mañana. */
    internal fun proximaHora(ahora: Long, hora: Int, minuto: Int, zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): Long {
        val ahoraZ = java.time.Instant.ofEpochMilli(ahora).atZone(zona)
        val hoy = ahoraZ.toLocalDate().atTime(hora, minuto).atZone(zona)
        return (if (hoy.isAfter(ahoraZ)) hoy else ahoraZ.toLocalDate().plusDays(1).atTime(hora, minuto).atZone(zona)).toInstant().toEpochMilli()
    }

    /**
     * Tras reiniciar el teléfono (Android borra las alarmas): si el aviso aún no tocaba, se vuelve a poner;
     * si tocaba mientras el teléfono estaba apagado, suena ya (y solo cierra si la sesión sigue abierta).
     */
    fun restaurar(c: Context, ahora: Long = System.currentTimeMillis(), alTerminar: () -> Unit = {}) {
        val cuando = prefs(c).getLong("cuando", 0L)
        when {
            cuando == 0L -> alTerminar()
            cuando > ahora -> { c.getSystemService(AlarmManager::class.java)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, intento(c)); alTerminar() }
            else -> sonar(c, alTerminar)
        }
    }

    fun cancelar(c: Context) {
        prefs(c).edit().clear().apply()
        c.getSystemService(AlarmManager::class.java)?.cancel(intento(c))
    }

    internal fun sonar(c: Context, alTerminar: () -> Unit = {}) {
        val p = prefs(c)
        val minutos = p.getInt("minutos", 0)
        val hora = p.getString("hora", null)
        val cerrar = p.getBoolean("cerrar", false)
        val habia = p.getLong("cuando", 0L) != 0L
        p.edit().clear().apply()
        if (SesionNauta.cuenta(c) == null || !habia) { alTerminar(); return }
        notificar(c, when {
            cerrar && hora != null -> "Son las $hora: cerrando la sesión Nauta"
            cerrar -> "Se acabó tu tiempo: cerrando la sesión Nauta"
            hora != null -> "Son las $hora en Nauta"
            else -> "Llevas $minutos min más en Nauta"
        }, if (cerrar) "ARVIKO cierra la sesión como pediste." else "Si ya terminaste, cierra la sesión para no gastar tiempo.")
        if (cerrar) CoroutineScope(Dispatchers.IO).launch {
            try {
                val r = runCatching { NautaDirecto.cerrar(c, desdeReceptor = true) }.getOrDefault(ResultadoCierre.SIN_RED)
                notificar(c, if (r == ResultadoCierre.CERRADA) "Sesión Nauta cerrada" else "No se cerró la sesión Nauta", NautaDirecto.mensaje(r))
            } finally { alTerminar() }
        } else alTerminar()
    }

    internal fun notificar(c: Context, titulo: String, texto: String) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Aviso de tiempo Nauta", NotificationManager.IMPORTANCE_HIGH).apply { description = "El aviso que programas en Nauta" })
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 7, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo).setContentText(texto).setAutoCancel(true).setContentIntent(abrir)
            .setCategory(NotificationCompat.CATEGORY_ALARM).build()
        try { nm.notify(ID, n) } catch (_: SecurityException) { }
    }
}

class AvisoNautaReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        // goAsync: Android no mata el proceso mientras se cierra la sesión.
        val fin = goAsync()
        AvisoNauta.sonar(c.applicationContext) { fin.finish() }
    }
}
