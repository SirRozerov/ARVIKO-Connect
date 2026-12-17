package org.arviko.connect.red

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.arviko.connect.R
import org.arviko.connect.datos.Preferencias
import org.arviko.connect.ui.IrAPestana
import org.arviko.connect.ui.Pestana

/**
 * Avisos de red que funcionan con la app cerrada sin gastar batería: Android guarda la petición
 * (registerNetworkCallback con PendingIntent) y despierta a [AvisoRedReceptor] solo cuando aparece una
 * red que la cumple. ARVIKO no hace ninguna petición propia para comprobar la conexión, no pide la
 * ubicación y nunca consulta a ETECSA ni entra a Nauta desde aquí.
 */
object AvisosRed {
    enum class Tipo(val clave: String, val codigo: Int) { INTERNET("aviso_internet", 51), PORTAL("aviso_portal", 52) }

    const val ACCION = "org.arviko.connect.AVISO_RED"
    private const val CANAL = "avisos_red"
    private const val ID_INTERNET = 7410
    private const val ID_PORTAL = 7411
    private const val MIN_ENTRE_AVISOS_MS = 10 * 60_000L
    private const val MARGEN_REGISTRO_MS = 5_000L

    private fun prefs(c: Context) = c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE)

    fun activo(c: Context, t: Tipo) = prefs(c).getBoolean(t.clave, false)

    fun activar(c: Context, t: Tipo, si: Boolean) {
        prefs(c).edit().putBoolean(t.clave, si).apply()
        if (si) registrar(c, t) else quitar(c, t)
    }

    /** Al abrir la app y al encender el teléfono: Android olvida estas peticiones al reiniciar o actualizar. */
    fun restaurar(c: Context) = Tipo.entries.forEach { if (activo(c, it)) registrar(c, it) }

    internal fun peticion(t: Tipo): NetworkRequest = when (t) {
        Tipo.INTERNET -> NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED).build()
        Tipo.PORTAL -> NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL).build()
    }

    // FLAG_MUTABLE a propósito: Android añade la red al intent al enviarlo. El intent es explícito a nuestro receptor.
    private fun pendiente(c: Context, t: Tipo): PendingIntent = PendingIntent.getBroadcast(c, t.codigo,
        Intent(c, AvisoRedReceptor::class.java).setAction(ACCION).putExtra("tipo", t.name),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))

    private fun registrar(c: Context, t: Tipo) {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return
        val pi = pendiente(c, t)
        prefs(c).edit().putLong("registrado_${t.clave}", System.currentTimeMillis()).apply()
        runCatching { cm.unregisterNetworkCallback(pi) }
        runCatching { cm.registerNetworkCallback(peticion(t), pi) }
    }

    private fun quitar(c: Context, t: Tipo) {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        runCatching { cm?.unregisterNetworkCallback(pendiente(c, t)) }
        NotificationManagerCompat.from(c).cancel(if (t == Tipo.INTERNET) ID_INTERNET else ID_PORTAL)
    }

    internal fun nombreRed(caps: NetworkCapabilities?): String = when {
        caps == null -> "tu conexión"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "datos móviles"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "cable"
        else -> "tu conexión"
    }

    /** Evita un aviso por cada cambio corto de red (p. ej. la Wi-Fi que se va y vuelve). */
    internal fun tocaAvisar(ultimoMs: Long, ahoraMs: Long) = ahoraMs - ultimoMs !in 0 until MIN_ENTRE_AVISOS_MS

    internal fun alRecibir(c: Context, t: Tipo, red: Network?, ahoraMs: Long = System.currentTimeMillis()) {
        if (!activo(c, t)) return
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return
        val caps = red?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }
        val clave = "ultimo_${t.clave}"
        // Android avisa al momento de la red que ya había al registrar (al abrir la app o al encender): eso no es un cambio.
        if (ahoraMs - prefs(c).getLong("registrado_${t.clave}", 0L) in 0 until MARGEN_REGISTRO_MS) return
        if (!tocaAvisar(prefs(c).getLong(clave, 0L), ahoraMs)) return
        when (t) {
            Tipo.INTERNET -> {
                if (caps != null && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
                notificar(c, ID_INTERNET, "Hay internet", "Ya tienes conexión por ${nombreRed(caps)}.", null)
            }
            Tipo.PORTAL -> {
                if (caps != null && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) return
                notificar(c, ID_PORTAL, "¿Entrar a Nauta?", "Te conectaste a una Wi-Fi que pide entrar. Toca para abrir Nauta en ARVIKO.",
                    IrAPestana.intent(c, Pestana.NAUTA))
            }
        }
        prefs(c).edit().putLong(clave, ahoraMs).apply()
    }

    private fun notificar(c: Context, id: Int, titulo: String, texto: String, abrirEn: Intent?) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Avisos de conexión", NotificationManager.IMPORTANCE_LOW))
        val intent = abrirEn ?: c.packageManager.getLaunchIntentForPackage(c.packageName)?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val abrir = intent?.let { PendingIntent.getActivity(c, id, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        val n = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo).setContentText(texto).setContentIntent(abrir).setAutoCancel(true)
            .setTimeoutAfter(30 * 60_000L).build()
        try { nm.notify(id, n) } catch (_: SecurityException) { }
    }
}

class AvisoRedReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED) { AvisosRed.restaurar(c.applicationContext); return }
        if (i.action != AvisosRed.ACCION) return
        val tipo = AvisosRed.Tipo.entries.firstOrNull { it.name == i.getStringExtra("tipo") } ?: return
        @Suppress("DEPRECATION")
        val red: Network? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(ConnectivityManager.EXTRA_NETWORK, Network::class.java)
            else i.getParcelableExtra(ConnectivityManager.EXTRA_NETWORK)
        AvisosRed.alRecibir(c.applicationContext, tipo, red)
    }
}
