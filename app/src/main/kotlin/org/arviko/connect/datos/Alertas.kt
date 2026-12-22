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
import java.util.Locale

/**
 * Alertas que la persona activa en Ajustes: saldo bajo (umbral elegible) y paquete a punto de vencer.
 * Solo usan lo que ya respondió ETECSA en consultas pedidas por la persona: nada se consulta solo.
 */
object Alertas {
    private const val CANAL = "alertas"
    internal const val ID_SALDO_BAJO = 7305
    val UMBRALES = listOf(25L, 50L, 100L, 200L)
    const val DIAS_ANTES = 2L
    val DIAS_OPCIONES = listOf(1L, 2L, 3L, 5L, 7L)
    private fun prefs(c: Context) = c.getSharedPreferences("avisos", Context.MODE_PRIVATE)
    /** Fechas ya avisadas por tipo: sin ellas no se podría reprogramar al cambiar los días o tras reiniciar. */
    private fun fechas(c: Context) = c.getSharedPreferences("avisos_fechas", Context.MODE_PRIVATE)
    const val ARCHIVO_FECHAS = "avisos_fechas"

    fun diasAntes(c: Context) = prefs(c).getLong("dias_antes", DIAS_ANTES).takeIf { it in DIAS_OPCIONES } ?: DIAS_ANTES

    fun ponerDiasAntes(c: Context, dias: Long) {
        if (dias !in DIAS_OPCIONES) return
        prefs(c).edit().putLong("dias_antes", dias).apply()
        reprogramar(c)
    }

    /** Vuelve a poner las alarmas de las fechas guardadas (al cambiar los días, al reiniciar el teléfono). */
    fun reprogramar(c: Context, hoy: LocalDate = LocalDate.now(), avisarYa: Boolean = false) {
        fechas(c).all.forEach { (k, v) ->
            val tipo = runCatching { TipoConsulta.valueOf(k) }.getOrNull() ?: return@forEach
            val dia = (v as? Long) ?: return@forEach
            programarVencimiento(c, tipo, LocalDate.ofEpochDay(dia), hoy, fechas(c).getString("renovar_$k", null), avisarYa)
        }
    }

    private val ACTIVA_HASTA = Regex("""activa\s+hasta\s+(?:el\s+)?(?:(\d{1,2})[-/](\d{1,2})[-/](\d{2}|\d{4})|(\d{4})-(\d{2})-(\d{2}))""", RegexOption.IGNORE_CASE)

    /** «Linea activa hasta 23-10-27» (o 2027-10-23 en los SMS): hasta cuándo la línea puede llamar y navegar. */
    fun lineaActivaHasta(texto: String?): LocalDate? {
        val m = ACTIVA_HASTA.find(texto ?: return null) ?: return null
        val g = m.groupValues
        return runCatching {
            if (g[4].isNotEmpty()) LocalDate.of(g[4].toInt(), g[5].toInt(), g[6].toInt())
            else LocalDate.of(if (g[3].length == 2) 2000 + g[3].toInt() else g[3].toInt(), g[2].toInt(), g[1].toInt())
        }.getOrNull()
    }

    fun saldoBajoActivo(c: Context) = prefs(c).getBoolean("saldo_bajo", false)
    fun umbralCup(c: Context) = prefs(c).getLong("umbral_cup", 50L)
    fun paquetesActivo(c: Context) = prefs(c).getBoolean("paquetes", false)
    fun activarSaldoBajo(c: Context, si: Boolean) = prefs(c).edit().putBoolean("saldo_bajo", si).apply()
    fun ponerUmbral(c: Context, cup: Long) = prefs(c).edit().putLong("umbral_cup", cup).apply()
    fun activarPaquetes(c: Context, si: Boolean) { prefs(c).edit().putBoolean("paquetes", si).apply(); reprogramar(c, avisarYa = si) }

    fun esBajo(centimos: Long, umbralCup: Long) = centimos < umbralCup * 100

    /** Las 9:00 de [dias] días antes de que venza. */
    fun momentoAviso(vence: LocalDate, dias: Long = DIAS_ANTES, zona: ZoneId = ZoneId.systemDefault()): Long =
        vence.minusDays(dias).atTime(9, 0).atZone(zona).toInstant().toEpochMilli()

    /** Tras consultar el saldo. */
    fun revisarSaldo(c: Context, centimos: Long) {
        if (!saldoBajoActivo(c) || !esBajo(centimos, umbralCup(c))) return
        notificar(c, ID_SALDO_BAJO, "Tu saldo está bajo", "Te quedan %.2f CUP (tu aviso es por debajo de %d CUP).".format(Locale.ROOT, centimos / 100.0, umbralCup(c)).replace('.', ','))
    }

    /**
     * Tras consultar un paquete (o el saldo, para la línea) con fecha: alarma [diasAntes] días antes, o aviso ya si falta
     * menos. Con [avisarYa] en false (reprogramar) no se repite un aviso que ya salió.
     */
    fun programarVencimiento(c: Context, tipo: TipoConsulta, vence: LocalDate, hoy: LocalDate = LocalDate.now(), renovar: String? = null,
        avisarYa: Boolean = true) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(c, 100 + tipo.ordinal,
            Intent(c, AlertaPaqueteReceptor::class.java).putExtra("tipo", tipo.name).putExtra("vence", vence.toEpochDay()).putExtra("renovar", renovar),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (vence.isBefore(hoy)) {
            am.cancel(pi)
            fechas(c).edit().remove(tipo.name).remove("renovar_${tipo.name}").apply()
            return
        }
        // Se guarda aunque el aviso esté apagado: al encenderlo no hace falta consultar otra vez.
        fechas(c).edit().putLong(tipo.name, vence.toEpochDay()).putString("renovar_${tipo.name}", renovar).apply()
        if (!paquetesActivo(c)) { am.cancel(pi); return }
        val cuando = momentoAviso(vence, diasAntes(c))
        if (cuando <= System.currentTimeMillis()) { am.cancel(pi); if (avisarYa && !yaAvisado(c, tipo, vence)) avisarVencimiento(c, tipo, vence, renovar) }
        else am.set(AlarmManager.RTC_WAKEUP, cuando, pi)
    }

    /** Por debajo de esto, «te quedan pocos datos». */
    const val POCOS_DATOS_BYTES = 200L * 1024 * 1024

    fun pocosDatos(bytes: Long) = bytes in 0 until POCOS_DATOS_BYTES

    /** Tras consultar los datos: aviso si quedan pocos (con el aviso de paquetes encendido). */
    fun revisarDatos(c: Context, bytes: Long, renovar: String?) {
        if (!paquetesActivo(c) || !pocosDatos(bytes)) return
        notificar(c, 7320, "Te quedan pocos datos", "Quedan ${bytes / (1024 * 1024)} MB." +
            if (renovar != null) " Toca «Renovar» para comprar otra vez tu plan." else "", renovar)
    }

    // ETECSA dice «válidos 23 días», así que la fecha calculada puede bailar un día entre dos consultas del mismo paquete.
    private fun yaAvisado(c: Context, tipo: TipoConsulta, vence: LocalDate): Boolean {
        val clave = "avisada_${tipo.name}"
        return fechas(c).contains(clave) && vence.toEpochDay() - fechas(c).getLong(clave, 0L) in -1L..1L
    }

    internal fun avisarVencimiento(c: Context, tipo: TipoConsulta, vence: LocalDate, renovar: String? = null) {
        if (!paquetesActivo(c)) return
        val que = when (tipo) {
            TipoConsulta.DATOS -> "Tus datos"
            TipoConsulta.BONO -> "Tu bono"
            TipoConsulta.VOZ -> "Tus minutos"
            TipoConsulta.SMS -> "Tus SMS"
            else -> "Tu paquete"
        }
        val fecha = org.arviko.connect.ui.FECHA_LARGA.format(vence)
        val salio = if (tipo == TipoConsulta.SALDO) notificar(c, 7310 + tipo.ordinal, "Tu línea vence pronto",
            "Está activa hasta el $fecha. Recarga antes para que siga activa.")
        else notificar(c, 7310 + tipo.ordinal, "$que vencen pronto", "Vencen el $fecha. Úsalos o compra otro a tiempo.", renovar)
        if (salio) fechas(c).edit().putLong("avisada_${tipo.name}", vence.toEpochDay()).apply()
    }

    private fun notificar(c: Context, id: Int, titulo: String, texto: String, renovar: String? = null): Boolean {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Alertas de saldo y paquetes", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 3, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val b = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo).setContentText(texto).setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setAutoCancel(true).setContentIntent(abrir)
        // «Renovar»: abre ARVIKO con la confirmación de compra de ese plan (como un favorito). Nunca compra sola.
        renovar?.let { plan ->
            val i = Intent(c, org.arviko.connect.MainActivity::class.java).setAction(Intent.ACTION_VIEW)
                .putExtra(org.arviko.connect.ui.Favoritos.EXTRA, org.arviko.connect.ui.Favoritos.dePlan(plan))
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            b.addAction(0, "Renovar", PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        val n = b.build()
        return try { nm.notify(id, n); true } catch (_: SecurityException) { false }
    }
}

class AlertaPaqueteReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val tipo = runCatching { TipoConsulta.valueOf(i.getStringExtra("tipo").orEmpty()) }.getOrNull() ?: return
        Alertas.avisarVencimiento(c, tipo, LocalDate.ofEpochDay(i.getLongExtra("vence", 0)),
            i.getStringExtra("renovar")?.takeIf { org.arviko.connect.ui.Favoritos.valido(org.arviko.connect.ui.Favoritos.dePlan(it)) })
    }
}
