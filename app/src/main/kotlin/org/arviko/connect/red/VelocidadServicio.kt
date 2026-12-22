package org.arviko.connect.red

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.TrafficStats
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import org.arviko.connect.datos.Preferencias
import java.util.Locale

/**
 * Velocidad de bajada y subida en la barra de estado y/o en la [Ventanita] flotante (una sola notificación para las dos). Solo mide con la pantalla encendida (cada
 * [INTERVALO_MS]); con la pantalla apagada se para y no despierta el teléfono. Lee los contadores de
 * Android (TrafficStats): no envía nada ni hace pruebas de velocidad.
 */
class VelocidadServicio : Service() {
    private val hilo = Handler(Looper.getMainLooper())
    private var rxAntes = 0L
    private var txAntes = 0L
    private var tAntes = 0L
    private var ventanita: Ventanita? = null

    private val medir = object : Runnable {
        override fun run() {
            actualizar()
            hilo.postDelayed(this, INTERVALO_MS)
        }
    }

    private val pantalla = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> hilo.removeCallbacks(medir)
                Intent.ACTION_SCREEN_ON -> empezar()
            }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val filtro = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF) }
        ContextCompat.registerReceiver(this, pantalla, filtro, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        // Lo primero, aunque luego sobre: Android cierra la app si el servicio se para sin haber llamado a startForeground.
        val n = notificacion(this, 0, 0)
        val tipo = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        val enPrimerPlano = runCatching { ServiceCompat.startForeground(this, ID, n, tipo) }.isSuccess
        if (i?.action == ARRANCAR) porArrancar.updateAndGet { (it - 1).coerceAtLeast(0) }
        if (!enPrimerPlano) { stopSelf(); return START_NOT_STICKY }
        if (i?.action == CERRAR_VENTANITA) Ventanita.activar(this, false)
        if (Ventanita.activa(this) && !Ventanita.puede(this)) Ventanita.activar(this, false)
        if (!necesario(this)) { ventanita?.quitar(); stopSelf(); return START_NOT_STICKY }
        if (Ventanita.activa(this)) {
            val v = ventanita ?: Ventanita(this) {
                Ventanita.activar(this, false)
                android.widget.Toast.makeText(this, "Ventanita cerrada. Se vuelve a encender en Más → Conexión.", android.widget.Toast.LENGTH_LONG).show()
            }.also { ventanita = it }
            if (!v.mostrar()) Ventanita.activar(this, false)
        } else { ventanita?.quitar(); ventanita = null }
        if (getSystemService(PowerManager::class.java)?.isInteractive != false) empezar()
        return START_STICKY
    }

    private fun empezar() {
        hilo.removeCallbacks(medir)
        rxAntes = TrafficStats.getTotalRxBytes(); txAntes = TrafficStats.getTotalTxBytes(); tAntes = SystemClock.elapsedRealtime()
        hilo.postDelayed(medir, INTERVALO_MS)
    }

    private fun actualizar() {
        val rx = TrafficStats.getTotalRxBytes(); val tx = TrafficStats.getTotalTxBytes(); val t = SystemClock.elapsedRealtime()
        val ms = (t - tAntes).coerceAtLeast(1)
        val bajada = porSegundo(rx - rxAntes, ms); val subida = porSegundo(tx - txAntes, ms)
        rxAntes = rx; txAntes = tx; tAntes = t
        ventanita?.poner(bajada, subida)
        if (activa(this)) runCatching { getSystemService(NotificationManager::class.java).notify(ID, notificacion(this, bajada, subida)) }
    }

    override fun onDestroy() {
        hilo.removeCallbacks(medir)
        ventanita?.quitar(); ventanita = null
        runCatching { unregisterReceiver(pantalla) }
        super.onDestroy()
    }

    companion object {
        const val ID = 7420
        const val INTERVALO_MS = 2_500L
        private const val CANAL = "velocidad"
        private const val CERRAR_VENTANITA = "org.arviko.connect.CERRAR_VENTANITA"
        private const val ARRANCAR = "org.arviko.connect.ARRANCAR_VELOCIDAD"
        internal val porArrancar = java.util.concurrent.atomic.AtomicInteger(0)

        fun activa(c: Context) = c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE).getBoolean("velocidad_barra", false)

        fun activar(c: Context, si: Boolean) {
            c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE).edit().putBoolean("velocidad_barra", si).apply()
            refrescar(c)
        }

        fun necesario(c: Context) = activa(c) || Ventanita.activa(c)

        internal fun refrescar(c: Context) {
            if (necesario(c)) iniciar(c)
            // Con un arranque en camino, pararlo desde aquí cerraría la app: el propio servicio se para al ver que sobra.
            else if (porArrancar.get() == 0) c.stopService(Intent(c, VelocidadServicio::class.java))
        }

        /** Desde la app abierta (Android no deja empezar un servicio así desde segundo plano). */
        fun iniciar(c: Context) {
            if (!necesario(c)) return
            porArrancar.incrementAndGet()
            runCatching { ContextCompat.startForegroundService(c, Intent(c, VelocidadServicio::class.java).setAction(ARRANCAR)) }
                .onFailure { porArrancar.decrementAndGet() }
        }

        /** Bytes en [ms] milisegundos → bytes por segundo. Los contadores pueden volver a 0 (p. ej. al cambiar de red). */
        internal fun porSegundo(bytes: Long, ms: Long): Long = if (bytes <= 0 || ms <= 0) 0 else bytes * 1000 / ms

        /** «1,2 MB/s», «850 KB/s», «0 KB/s». */
        internal fun texto(bps: Long): String = when {
            bps >= 1_000_000 -> String.format(Locale.ROOT, "%.1f MB/s", bps / 1_000_000.0).replace('.', ',')
            else -> "${bps / 1000} KB/s"
        }

        /** Lo que cabe en el icono de la barra: «1,2» y «MB», o «850» y «KB». */
        internal fun partesIcono(bps: Long): Pair<String, String> = when {
            bps >= 10_000_000 -> "${bps / 1_000_000}" to "MB"
            bps >= 1_000_000 -> String.format(Locale.ROOT, "%.1f", bps / 1_000_000.0).replace('.', ',') to "MB"
            else -> "${bps / 1000}" to "KB"
        }

        private fun icono(bps: Long): IconCompat {
            val (numero, unidad) = partesIcono(bps)
            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val lienzo = Canvas(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
            p.textSize = if (numero.length > 3) 44f else 56f
            lienzo.drawText(numero, 48f, 52f, p)
            p.textSize = 36f
            lienzo.drawText(unidad, 48f, 90f, p)
            return IconCompat.createWithBitmap(b)
        }

        internal fun notificacion(c: Context, bajada: Long, subida: Long): android.app.Notification {
            if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Velocidad en la barra", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
            val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                PendingIntent.getActivity(c, 5, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            }
            val barra = activa(c)
            val b = NotificationCompat.Builder(c, CANAL)
                .setContentTitle(if (barra) "↓ ${texto(bajada)}   ↑ ${texto(subida)}" else "Ventanita de velocidad")
                .setContentText("Se apaga en ARVIKO: Más → Conexión")
                .setContentIntent(abrir).setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
            if (Ventanita.activa(c)) b.addAction(0, "Cerrar ventanita", PendingIntent.getService(c, 6,
                Intent(c, VelocidadServicio::class.java).setAction(CERRAR_VENTANITA), PendingIntent.FLAG_IMMUTABLE))
            return if (barra) b.setSmallIcon(icono(bajada)).build() else b.setSmallIcon(org.arviko.connect.R.drawable.ic_notificacion).build()
        }
    }
}
