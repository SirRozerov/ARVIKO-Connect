package org.arviko.connect.nauta

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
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

    internal data class Programado(val cuando: Long, val minutos: Int, val hora: String?, val cerrar: Boolean)

    internal fun programado(c: Context): Programado? = prefs(c).let { p ->
        p.getLong("cuando", 0L).takeIf { it > 0 }?.let { Programado(it, p.getInt("minutos", 0), p.getString("hora", null), p.getBoolean("cerrar", false)) }
    }

    private fun poner(c: Context, cuando: Long, minutos: Int, hora: String?, cerrarSola: Boolean) {
        guardar(c, Programado(cuando, minutos, hora, cerrarSola))
        ponerAlarma(c, cuando)
    }

    private fun guardar(c: Context, a: Programado) {
        prefs(c).edit().putLong("cuando", a.cuando).putInt("minutos", a.minutos).putString("hora", a.hora).putBoolean("cerrar", a.cerrar)
            .putLong("cuando_encendido", SystemClock.elapsedRealtime() + a.cuando - System.currentTimeMillis()).putInt("encendido", encendido(c)).apply()
    }

    private fun encendido(c: Context): Int = runCatching {
        android.provider.Settings.Global.getInt(c.contentResolver, android.provider.Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)

    fun puedeSerExacta(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    private fun ponerAlarma(c: Context, cuando: Long) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        // El permiso puede quitarse entre la comprobación y la llamada: entonces vale más un aviso con retraso que ninguno.
        val exacta = puedeSerExacta(c) &&
            runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, intento(c)) }.isSuccess
        if (!exacta) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, intento(c))
    }

    /** Tras reconectar: el mismo aviso para la sesión nueva; si su hora pasó mientras tanto, suena ya. */
    internal fun reponer(c: Context, a: Programado) {
        guardar(c, a)
        restaurar(c)
    }

    /** Cambió la hora o la zona: «a las 21:00» sigue siendo a las 21:00, y «en 30 min» siguen siendo 30 min de verdad. */
    fun alCambiarHora(c: Context, ahora: Long = System.currentTimeMillis(), alTerminar: () -> Unit = {}) {
        val a = programado(c)
        if (a != null) {
            val p = prefs(c)
            val nuevo = when {
                a.hora != null -> if (a.cuando <= ahora) a.cuando else a.hora.split(':').let { (h, m) -> proximaHora(ahora, h.toInt(), m.toInt()) }
                p.contains("cuando_encendido") && p.getInt("encendido", -2) == encendido(c) ->
                    ahora + p.getLong("cuando_encendido", 0L) - SystemClock.elapsedRealtime()
                else -> a.cuando
            }
            guardar(c, a.copy(cuando = nuevo))
        }
        restaurar(c, ahora, alTerminar)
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
            cuando > ahora -> { ponerAlarma(c, cuando); alTerminar() }
            else -> sonar(c, alTerminar)
        }
    }

    fun cancelar(c: Context) {
        prefs(c).edit().clear().apply()
        c.getSystemService(AlarmManager::class.java)?.cancel(intento(c))
    }

    internal fun sonar(c: Context, alTerminar: () -> Unit = {}) {
        // La alarma y el repaso al abrir la app pueden coincidir: solo uno se lleva el aviso.
        val a = synchronized(this) { programado(c).also { prefs(c).edit().clear().apply() } }
        if (SesionNauta.cuenta(c) == null || a == null) { alTerminar(); return }
        val minutos = a.minutos; val hora = a.hora; val cerrar = a.cerrar
        notificar(c, when {
            cerrar && hora != null -> "Son las $hora: cerrando la sesión Nauta"
            cerrar -> "Se acabó tu tiempo: cerrando la sesión Nauta"
            hora != null -> "Son las $hora en Nauta"
            else -> "Llevas $minutos min más en Nauta"
        }, if (cerrar) "ARVIKO cierra la sesión como pediste." else "Si ya terminaste, cierra la sesión para no gastar tiempo.")
        if (cerrar) CoroutineScope(Dispatchers.IO).launch {
            try {
                val r = runCatching { NautaDirecto.cerrar(c, desdeReceptor = true) }.getOrDefault(ResultadoCierre.SIN_RED)
                notificar(c, NautaDirecto.titulo(r), NautaDirecto.mensaje(r))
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
