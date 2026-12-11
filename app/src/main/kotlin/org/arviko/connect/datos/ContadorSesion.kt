package org.arviko.connect.datos

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.arviko.connect.R
import java.time.LocalDate
import java.time.YearMonth

/**
 * Contador de la sesión Nauta abierta en la ventana oficial. Lo arranca la persona («He iniciado
 * sesión»): ARVIKO no sabe cuándo entra porque no inicia la sesión por ella. Mientras corre hay una
 * notificación fija con un cronómetro de Android (sin servicio en segundo plano: no gasta batería).
 */
object ContadorSesion {
    private const val CANAL = "sesion_nauta"
    private const val ID = 7301
    private const val CLAVE = "inicio_ms"

    private fun prefs(c: Context) = c.getSharedPreferences("sesion_nauta", Context.MODE_PRIVATE)

    /** Cuándo empezó (milisegundos de reloj), o null si no hay sesión contada. */
    fun inicio(c: Context): Long? = prefs(c).getLong(CLAVE, 0L).takeIf { it > 0 }

    fun iniciar(c: Context, ahora: Long = System.currentTimeMillis(), titulo: String = "Sesión Nauta abierta", alias: String = "Portal Nauta") {
        prefs(c).edit().putLong(CLAVE, ahora).putString("titulo", titulo).putString("alias", alias).apply()
        notificar(c, ahora)
    }

    fun terminar(c: Context, ahora: Long = System.currentTimeMillis(), registrar: Boolean = true) {
        if (registrar) inicio(c)?.let { HistorialNauta.anotar(c, SesionPasada(prefs(c).getString("alias", null) ?: "Portal Nauta", it, ahora)) }
        prefs(c).edit().remove(CLAVE).apply()
        NotificationManagerCompat.from(c).cancel(ID)
        org.arviko.connect.widget.WidgetSaldo.actualizar(c)
    }

    /** Repinta la notificación (p. ej. cuando el portal da el tiempo restante). */
    fun renotificar(c: Context) { inicio(c)?.let { notificar(c, it) } }

    private fun notificar(c: Context, inicio: Long) {
        org.arviko.connect.widget.WidgetSaldo.actualizar(c)
        val directa = org.arviko.connect.nauta.SesionNauta.cuenta(c) != null
        // Con el tiempo restante del portal, la notificación cuenta hacia atrás; si no, cuenta lo que llevas.
        val fin = org.arviko.connect.nauta.SesionNauta.restante(c)?.let { (seg, en) -> en + seg * 1000 }?.takeIf { it > System.currentTimeMillis() }
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Sesión Nauta", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Tiempo que llevas conectado a Nauta"
                },
            )
        }
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 0, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(prefs(c).getString("titulo", null) ?: "Sesión Nauta abierta")
            .setContentText(when {
                fin != null -> "Tiempo restante de tu cuenta. Toca «Cerrar sesión» al terminar."
                directa -> "Tiempo conectado. Toca «Cerrar sesión» al terminar."
                else -> "Recuerda cerrarla en la ventana oficial."
            })
            .setWhen(fin ?: inicio).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(fin != null)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(abrir)
            .apply {
                // Android 16+: el contador sale como «Live Update» en la barra de estado. Solo si la persona lo activa.
                if (Preferencias.contadorEnBarra(c)) setRequestPromotedOngoing(true)
                if (directa) addAction(0, "Cerrar sesión", PendingIntent.getBroadcast(c, 4,
                    Intent(c, org.arviko.connect.nauta.CerrarSesionReceptor::class.java), PendingIntent.FLAG_IMMUTABLE))
            }
            .build()
        try { nm.notify(ID, n) } catch (_: SecurityException) { /* sin permiso: el contador sigue en la app */ }
    }
}

/** Próximo día de pago de Nauta Hogar: si el mes no tiene ese día (31 en abril), el último del mes. */
fun proximoPago(hoy: LocalDate, dia: Int): LocalDate {
    fun en(m: YearMonth) = m.atDay(dia.coerceAtMost(m.lengthOfMonth()))
    val este = en(YearMonth.from(hoy))
    return if (!este.isBefore(hoy)) este else en(YearMonth.from(hoy).plusMonths(1))
}
