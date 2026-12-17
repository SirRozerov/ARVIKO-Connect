package org.arviko.connect.acerca

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.arviko.connect.BuildConfig
import org.arviko.connect.R
import java.util.concurrent.TimeUnit

/**
 * «Avisarme de versiones nuevas»: cada 3 h (o 6, 12, 24, a elegir), con internet, consulta el version.json de la web de ARVIKO
 * (sin datos de la persona) y avisa UNA vez por versión. Se apaga en Más → Acerca de. Mientras no haya
 * nada publicado (404) no hace nada. Nunca descarga ni instala: la notificación abre ARVIKO.
 */
class AvisoVersion(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        // Aprovecha este aviso que ya existe para que el widget cambie de traje en las fechas especiales.
        runCatching { org.arviko.connect.widget.WidgetSaldo.actualizar(c) }
        if (!activo(c) || BuildConfig.URL_VERSION.isBlank()) return Result.success()
        val r = Actualizacion.buscar(BuildConfig.URL_VERSION, BuildConfig.VERSION_CODE)
        if (r is EstadoActualizacion.Nueva) VersionNueva.guardar(c, r.v)
        if (r is EstadoActualizacion.Nueva && debeAvisar(prefs(c).getInt(AVISADA, 0), r.v.codigo)) {
            avisar(c, r.v.nombre)
            prefs(c).edit().putInt(AVISADA, r.v.codigo).apply()
        }
        return Result.success()
    }

    companion object {
        /** Cada cuántas horas se mira. 3 h por defecto (Roz, 10 dic 2026). */
        val OPCIONES_HORAS = listOf(3, 6, 12, 24)
        const val HORAS_POR_DEFECTO = 3
        // El nombre del trabajo no cambia: así la versión nueva reemplaza al de 6 h en vez de duplicarlo.
        private const val NOMBRE = "aviso-version-6h"
        private const val CANAL = "versiones"
        private const val AVISADA = "avisada"
        private fun prefs(c: Context) = c.getSharedPreferences("versiones", Context.MODE_PRIVATE)

        fun activo(c: Context) = prefs(c).getBoolean("activo", true)
        fun soloWifi(c: Context) = prefs(c).getBoolean("solo_wifi", false)
        fun horas(c: Context) = prefs(c).getInt("horas", HORAS_POR_DEFECTO).takeIf { it in OPCIONES_HORAS } ?: HORAS_POR_DEFECTO

        /** Una sola notificación por versión. */
        fun debeAvisar(yaAvisada: Int, nueva: Int) = nueva > yaAvisada

        fun guardar(c: Context, activo: Boolean, soloWifi: Boolean, horas: Int = horas(c)) {
            prefs(c).edit().putBoolean("activo", activo).putBoolean("solo_wifi", soloWifi)
                .putInt("horas", horas.takeIf { it in OPCIONES_HORAS } ?: HORAS_POR_DEFECTO).apply()
            programar(c)
        }

        /** Siempre UPDATE: si cambió el intervalo (o venía el de 6 h de antes), se aplica sin duplicar. */
        fun programar(c: Context) = runCatching {
            val wm = WorkManager.getInstance(c)
            if (!activo(c)) { wm.cancelUniqueWork(NOMBRE); return@runCatching }
            val red = if (soloWifi(c)) NetworkType.UNMETERED else NetworkType.CONNECTED
            val pedido = PeriodicWorkRequestBuilder<AvisoVersion>(horas(c).toLong(), TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(red).build()).build()
            wm.enqueueUniquePeriodicWork(NOMBRE, ExistingPeriodicWorkPolicy.UPDATE, pedido)
        }

        private fun avisar(c: Context, version: String) {
            val nm = NotificationManagerCompat.from(c)
            if (!nm.areNotificationsEnabled()) return
            if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CANAL, "Versiones nuevas", NotificationManager.IMPORTANCE_LOW))
            val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                PendingIntent.getActivity(c, 9, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            }
            val n = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
                .setContentTitle("Hay una versión nueva de ARVIKO Connect")
                .setContentText("Versión $version. Ábrela en Más → Buscar actualización.")
                .setAutoCancel(true).setContentIntent(abrir).build()
            try { nm.notify(901, n) } catch (_: SecurityException) { }
        }
    }
}
