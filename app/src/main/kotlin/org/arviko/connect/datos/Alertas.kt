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
import org.arviko.connect.R
import org.arviko.connect.core.model.TipoConsulta
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Alertas que la persona activa en Ajustes: saldo bajo (umbral elegible) y paquete a punto de vencer.
 * Solo usan lo que ya respondió ETECSA en consultas pedidas por la persona: nada se consulta solo.
 */
object Alertas {
    private const val CANAL = "alertas"
    val UMBRALES = listOf(25L, 50L, 100L, 200L)
    const val DIAS_ANTES = 2L
    private fun prefs(c: Context) = c.getSharedPreferences("avisos", Context.MODE_PRIVATE)

    fun saldoBajoActivo(c: Context) = prefs(c).getBoolean("saldo_bajo", false)
    fun umbralCup(c: Context) = prefs(c).getLong("umbral_cup", 50L)
    fun paquetesActivo(c: Context) = prefs(c).getBoolean("paquetes", false)
    fun activarSaldoBajo(c: Context, si: Boolean) = prefs(c).edit().putBoolean("saldo_bajo", si).apply()
    fun ponerUmbral(c: Context, cup: Long) = prefs(c).edit().putLong("umbral_cup", cup).apply()
    fun activarPaquetes(c: Context, si: Boolean) = prefs(c).edit().putBoolean("paquetes", si).apply()

    fun esBajo(centimos: Long, umbralCup: Long) = centimos < umbralCup * 100

    /** Las 9:00 de [DIAS_ANTES] días antes de que venza. */
    fun momentoAviso(vence: LocalDate, zona: ZoneId = ZoneId.systemDefault()): Long =
        vence.minusDays(DIAS_ANTES).atTime(9, 0).atZone(zona).toInstant().toEpochMilli()

    /** Tras consultar el saldo. */
    fun revisarSaldo(c: Context, centimos: Long) {
        if (!saldoBajoActivo(c) || !esBajo(centimos, umbralCup(c))) return
        notificar(c, 7303, "Tu saldo está bajo", "Te quedan %.2f CUP (tu aviso es por debajo de %d CUP).".format(Locale.ROOT, centimos / 100.0, umbralCup(c)).replace('.', ','))
    }

    /** Tras consultar un paquete con fecha de vencimiento: alarma dos días antes (o aviso ya si falta menos). */
    fun programarVencimiento(c: Context, tipo: TipoConsulta, vence: LocalDate, hoy: LocalDate = LocalDate.now()) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(c, 100 + tipo.ordinal,
            Intent(c, AlertaPaqueteReceptor::class.java).putExtra("tipo", tipo.name).putExtra("vence", vence.toEpochDay()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!paquetesActivo(c) || vence.isBefore(hoy)) { am.cancel(pi); return }
        val cuando = momentoAviso(vence)
        if (cuando <= System.currentTimeMillis()) { am.cancel(pi); avisarVencimiento(c, tipo, vence) }
        else am.set(AlarmManager.RTC_WAKEUP, cuando, pi)
    }

    internal fun avisarVencimiento(c: Context, tipo: TipoConsulta, vence: LocalDate) {
        if (!paquetesActivo(c)) return
        val que = when (tipo) {
            TipoConsulta.DATOS -> "Tus datos"
            TipoConsulta.BONO -> "Tu bono"
            TipoConsulta.VOZ -> "Tus minutos"
            TipoConsulta.SMS -> "Tus SMS"
            else -> "Tu paquete"
        }
        val fecha = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es")).format(vence)
        notificar(c, 7310 + tipo.ordinal, "$que vencen pronto", "Vencen el $fecha. Úsalos o compra otro a tiempo.")
    }

    private fun notificar(c: Context, id: Int, titulo: String, texto: String) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Alertas de saldo y paquetes", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 3, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo).setContentText(texto).setAutoCancel(true).setContentIntent(abrir).build()
        try { nm.notify(id, n) } catch (_: SecurityException) { }
    }
}

class AlertaPaqueteReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val tipo = runCatching { TipoConsulta.valueOf(i.getStringExtra("tipo").orEmpty()) }.getOrNull() ?: return
        Alertas.avisarVencimiento(c, tipo, LocalDate.ofEpochDay(i.getLongExtra("vence", 0)))
    }
}
