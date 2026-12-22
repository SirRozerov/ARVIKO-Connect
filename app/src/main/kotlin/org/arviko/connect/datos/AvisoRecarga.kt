package org.arviko.connect.datos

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.arviko.connect.R
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.core.parser.Recarga
import org.arviko.connect.telefonia.Sims
import org.arviko.connect.ui.estadoRecarga
import java.time.LocalDate
import java.time.ZoneId

/**
 * Aviso el día en que se puede volver a recargar (lo pide la persona en Ajustes). La fecha sale de
 * la última respuesta de *222*732# o, sin ella, del cálculo con las recargas apuntadas. Una alarma
 * inexacta de Android a las 9:00 de ese día: sin servicio en segundo plano, sin consultas USSD solas.
 */
object AvisoRecarga {
    private const val CANAL = "recarga"
    internal const val ID = 7304
    private fun prefs(c: Context) = c.getSharedPreferences("avisos", Context.MODE_PRIVATE)

    fun activo(c: Context) = prefs(c).getBoolean("recarga", false)

    fun activar(c: Context, si: Boolean) {
        prefs(c).edit().putBoolean("recarga", si).apply()
        if (si) Logros.conseguir(c, Logro.PUNTUAL)
        reprogramar(c)
    }

    val HORAS = listOf(7, 9, 12, 18, 21)
    val DIAS_ANTES = listOf(0, 1, 2)
    fun hora(c: Context) = prefs(c).getInt("recarga_hora", 9).takeIf { it in HORAS } ?: 9
    fun diasAntes(c: Context) = prefs(c).getInt("recarga_dias_antes", 0).takeIf { it in DIAS_ANTES } ?: 0

    fun elegir(c: Context, hora: Int, diasAntes: Int) {
        prefs(c).edit().putInt("recarga_hora", hora.takeIf { it in HORAS } ?: 9)
            .putInt("recarga_dias_antes", diasAntes.takeIf { it in DIAS_ANTES } ?: 0).apply()
        reprogramar(c)
    }

    /** A la [hora] del día [desde] menos [diasAntes], en la hora del teléfono. */
    fun momento(desde: LocalDate, zona: ZoneId = ZoneId.systemDefault(), hora: Int = 9, diasAntes: Int = 0): Long =
        desde.minusDays(diasAntes.toLong()).atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    fun textoAviso(desde: LocalDate, hoy: LocalDate): Pair<String, String> {
        val dias = java.time.temporal.ChronoUnit.DAYS.between(hoy, desde)
        if (dias <= 0) return "Ya puedes recargar" to "Desde hoy ETECSA te deja recargar de nuevo."
        val fecha = desde.format(org.arviko.connect.ui.FECHA_LARGA)
        return "Pronto podrás recargar" to (if (dias == 1L) "Mañana, $fecha, ETECSA te deja recargar de nuevo." else "El $fecha (en $dias días) ETECSA te deja recargar de nuevo.")
    }

    /** Vuelve a calcular la alarma (tras una consulta, una recarga apuntada, un cambio de SIM o al encender). */
    fun reprogramar(c: Context) {
        val app = c.applicationContext
        CoroutineScope(Dispatchers.IO).launch { runCatching { programar(app) } }
    }

    private fun intencion(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, AvisoRecargaReceptor::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    suspend fun programar(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = intencion(c)
        val estado = if (activo(c)) estadoActual(c) else null
        if (estado is EstadoRecarga.Bloqueada) {
            val cuando = momento(estado.desde, hora = hora(c), diasAntes = diasAntes(c))
            // Con la hora ya pasada la alarma suena al momento, y esto se llama tras cada consulta: solo una vez por fecha.
            if (cuando <= System.currentTimeMillis() && prefs(c).getLong("recarga_avisada", -1L) == estado.desde.toEpochDay()) { am.cancel(pi); return }
            am.set(AlarmManager.RTC_WAKEUP, cuando, pi)
            prefs(c).edit().putLong("recarga_desde", estado.desde.toEpochDay()).apply()
        } else am.cancel(pi)
    }

    /** Lo que se sabe ahora de la próxima recarga para la SIM elegida. */
    suspend fun estadoActual(c: Context): EstadoRecarga? {
        val subId = Sims.elegida(c, Sims.lista(c))?.subId ?: -1
        val dao = BaseConnect.de(c).consultas()
        val respuesta = dao.ultimas(subId).first().firstOrNull { it.tipo == TipoConsulta.PROXIMA_RECARGA.name }?.respuesta
        val recargas = dao.recargas(subId).first().map { Recarga(LocalDate.ofEpochDay(it.diaEpoca), it.importeCup) }
        return estadoRecarga(respuesta, recargas, LocalDate.now())
    }

    fun notificar(c: Context) {
        val nm = NotificationManagerCompat.from(c)
        if (!activo(c) || !nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Día de recarga", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Te avisa el día en que ya puedes volver a recargar"
                },
            )
        }
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 1, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val desde = prefs(c).getLong("recarga_desde", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)
        val texto = textoAviso(desde ?: LocalDate.now(), LocalDate.now())
        val n = NotificationCompat.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(texto.first)
            .setContentText(texto.second)
            .setAutoCancel(true).setContentIntent(abrir)
            .build()
        try { nm.notify(ID, n) } catch (_: SecurityException) { return }
        desde?.let { prefs(c).edit().putLong("recarga_avisada", it.toEpochDay()).apply() }
    }
}

/** Suena la alarma del día de recarga. */
class AvisoRecargaReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = AvisoRecarga.notificar(c)
}

/**
 * Al encender el teléfono Android borra las alarmas: se vuelven a poner. También al cambiar la hora o la zona
 * (las alarmas guardan el instante, no «a las 9:00») y al dar el permiso de alarmas exactas.
 */
class ArranqueReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action in SIN_REINICIO) { reponerAlarmas(c.applicationContext); return }
        if (i.action != Intent.ACTION_BOOT_COMPLETED) return
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            var esperaNauta = false
            try {
                runCatching { AvisoRecarga.programar(c.applicationContext) }
                runCatching { Alertas.reprogramar(c.applicationContext) }
                // Android borra las notificaciones al reiniciar; la sesión Nauta guardada puede seguir abierta en ETECSA.
                runCatching { ContadorSesion.renotificar(c.applicationContext) }
                runCatching { NotificacionSaldo.pintar(c.applicationContext) }
                runCatching { org.arviko.connect.red.AvisosRed.restaurar(c.applicationContext) }
                runCatching { org.arviko.connect.nauta.AvisoPocoTiempo.reprogramar(c.applicationContext) }
                esperaNauta = runCatching { org.arviko.connect.nauta.AvisoNauta.restaurar(c.applicationContext) { fin.finish() } }.isSuccess
            } finally { if (!esperaNauta) fin.finish() }
        }
    }

    private fun reponerAlarmas(c: Context) {
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            var esperaNauta = false
            try {
                runCatching { AvisoRecarga.programar(c) }
                runCatching { Alertas.reprogramar(c) }
                runCatching { org.arviko.connect.nauta.AvisoPocoTiempo.reprogramar(c) }
                esperaNauta = runCatching { org.arviko.connect.nauta.AvisoNauta.alCambiarHora(c) { fin.finish() } }.isSuccess
            } finally { if (!esperaNauta) fin.finish() }
        }
    }

    private companion object {
        val SIN_REINICIO = setOf(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")
    }
}
