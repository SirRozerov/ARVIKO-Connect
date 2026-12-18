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
import org.arviko.connect.R

/**
 * Aviso automático de «te queda poco tiempo» en la cuenta Nauta. Usa el tiempo restante que ya dio el portal
 * (no pregunta nada nuevo ni lanza USSD): una alarma inexacta y una notificación local, una sola vez por sesión.
 */
object AvisoPocoTiempo {
    /** Minutos que quedan para avisar; 0 es apagado. */
    val UMBRALES_MIN = listOf(0, 15, 30, 60, 120, 300)
    private const val UMBRAL_DE_SERIE = 60
    private const val CANAL = "poco_tiempo_nauta"
    private const val ID = 7303

    internal sealed interface Decision {
        data object Nada : Decision
        data object Ahora : Decision
        data class Luego(val cuandoMs: Long) : Decision
    }

    private fun prefs(c: Context) = c.getSharedPreferences("aviso_poco_tiempo", Context.MODE_PRIVATE)

    fun umbralMin(c: Context): Int = prefs(c).getInt("umbral_min", UMBRAL_DE_SERIE).takeIf { it in UMBRALES_MIN } ?: UMBRAL_DE_SERIE

    fun ponerUmbralMin(c: Context, min: Int) {
        prefs(c).edit().putInt("umbral_min", min.takeIf { it in UMBRALES_MIN } ?: UMBRAL_DE_SERIE).apply()
        quitarAlarma(c)
        reprogramar(c)
    }

    internal fun decidir(finMs: Long?, umbralMin: Int, ahora: Long, yaAvisado: Boolean): Decision {
        if (finMs == null || umbralMin <= 0 || yaAvisado || finMs <= ahora) return Decision.Nada
        val cuando = finMs - umbralMin * 60_000L
        return if (cuando <= ahora) Decision.Ahora else Decision.Luego(cuando)
    }

    internal fun textoDuracion(minutos: Long): String {
        val m = minutos.coerceAtLeast(1)
        return when {
            m < 60 -> "$m min"
            m % 60 == 0L -> "${m / 60} h"
            else -> "${m / 60} h ${m % 60} min"
        }
    }

    /** Nueva sesión: el aviso de la anterior ya no cuenta. */
    fun nuevaSesion(c: Context) { prefs(c).edit().putBoolean("avisado", false).apply() }

    fun cancelar(c: Context) {
        prefs(c).edit().putBoolean("avisado", false).apply()
        quitarAlarma(c)
    }

    /** Se llama cuando el portal da (o renueva) el tiempo restante, y tras reiniciar el teléfono. */
    fun reprogramar(c: Context, ahora: Long = System.currentTimeMillis()) {
        val fin = if (SesionNauta.cuenta(c) == null) null else SesionNauta.restante(c)?.let { (seg, en) -> en + seg * 1000 }
        when (val d = decidir(fin, umbralMin(c), ahora, prefs(c).getBoolean("avisado", false))) {
            Decision.Nada -> quitarAlarma(c)
            Decision.Ahora -> { quitarAlarma(c); avisar(c, fin!!, ahora) }
            is Decision.Luego ->
                // Inexacta a propósito: no pide el permiso de alarmas exactas.
                c.getSystemService(AlarmManager::class.java)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, d.cuandoMs, intento(c))
        }
    }

    private fun avisar(c: Context, finMs: Long, ahora: Long) {
        prefs(c).edit().putBoolean("avisado", true).apply()
        notificar(c, "Te queda poco tiempo en Nauta",
            "Quedan unos ${textoDuracion((finMs - ahora) / 60_000)} en tu cuenta. Si ya terminaste, cierra la sesión.")
    }

    private fun intento(c: Context) = PendingIntent.getBroadcast(c, 9, Intent(c, AvisoPocoTiempoReceptor::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun quitarAlarma(c: Context) { c.getSystemService(AlarmManager::class.java)?.cancel(intento(c)) }

    private fun notificar(c: Context, titulo: String, texto: String) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Poco tiempo en Nauta", NotificationManager.IMPORTANCE_HIGH).apply { description = "Aviso automático cuando a tu cuenta le queda poco tiempo" })
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 10, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo).setContentText(texto).setAutoCancel(true).setContentIntent(abrir)
            .setCategory(NotificationCompat.CATEGORY_STATUS).build()
        try { nm.notify(ID, n) } catch (_: SecurityException) { }
    }
}

class AvisoPocoTiempoReceptor : BroadcastReceiver() {
    // El tiempo restante pudo renovarse desde que se puso la alarma: se vuelve a decidir con el dato de ahora.
    override fun onReceive(c: Context, i: Intent) = AvisoPocoTiempo.reprogramar(c.applicationContext)
}
