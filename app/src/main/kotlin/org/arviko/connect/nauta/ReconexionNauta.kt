package org.arviko.connect.nauta

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.arviko.connect.R
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.Preferencias
import org.arviko.connect.datos.RepositorioNauta

/**
 * Reconexión de Nauta, apagada por defecto. Solo con ARVIKO abierto en pantalla (se escucha la Wi-Fi
 * entre onResume y onPause): sin servicio ni ubicación en segundo plano. Reconecta solo si la sesión
 * que abrió ARVIKO se cayó en la MISMA Wi-Fi (mismo nombre) y con la misma cuenta, con un tope de
 * intentos, y avisa con una notificación.
 */
object ReconexionNauta {
    const val MAX_INTENTOS = 3
    private val ESPERAS_MS = listOf(3_000L, 10_000L, 30_000L)
    private const val CANAL = "reconexion_nauta"
    private const val ID = 7430

    /** Wi-Fi que ve ahora la app abierta (con su nombre solo si Android lo da). */
    @Volatile internal var ssidActual: String? = null
    private var trabajo: Job? = null

    private fun prefs(c: Context) = c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE)
    fun activa(c: Context) = prefs(c).getBoolean("reconexion_nauta", false)
    fun activar(c: Context, si: Boolean) = prefs(c).edit().putBoolean("reconexion_nauta", si).apply()

    /** Tras entrar con ARVIKO: se apunta en qué Wi-Fi se abrió la sesión (vacío si no se sabe el nombre). */
    fun alEntrar(c: Context) {
        prefs(c).edit().putString("reconexion_ssid", limpiar(ssidActual).orEmpty()).apply()
    }

    internal fun limpiar(ssid: String?): String? = ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }

    internal fun debeReconectar(activa: Boolean, cuentaSesion: String?, ssidSesion: String?, ssidAhora: String?, pidePortal: Boolean, enCurso: Boolean): Boolean =
        activa && pidePortal && !enCurso && cuentaSesion != null &&
            limpiar(ssidSesion) != null && limpiar(ssidSesion) == limpiar(ssidAhora)

    internal fun alCambiarRed(c: Context, alcance: CoroutineScope, caps: NetworkCapabilities) {
        if (Build.VERSION.SDK_INT >= 29) (caps.transportInfo as? WifiInfo)?.ssid?.let { s -> limpiar(s)?.let { ssidActual = it } }
        val pidePortal = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        if (!debeReconectar(activa(c), SesionNauta.cuenta(c), prefs(c).getString("reconexion_ssid", null), ssidActual, pidePortal,
                trabajo?.isActive == true)) return
        trabajo = alcance.launch { reconectar(c) }
    }

    internal fun parar(c: Context) {
        if (trabajo?.isActive == true) { trabajo?.cancel(); NotificationManagerCompat.from(c).cancel(ID) }
        trabajo = null
    }

    private suspend fun reconectar(c: Context) {
        val id = SesionNauta.cuenta(c) ?: return
        val ssid = prefs(c).getString("reconexion_ssid", null)
        val cuenta = runCatching { RepositorioNauta.de(c).una(id) }.getOrNull() ?: return
        val nombre = cuenta.alias.ifBlank { "tu cuenta" }
        // La sesión de antes ya no vale (el portal vuelve a pedir entrar): se olvida sin avisar a ETECSA.
        val aviso = AvisoNauta.programado(c)
        NautaDirecto.olvidar(c)
        // En finally: si la persona sale de la app justo al entrar, la sesión queda abierta y su cierre no puede perderse.
        try { intentar(c, cuenta, nombre, ssid) }
        finally { if (aviso != null && SesionNauta.cuenta(c) == id) AvisoNauta.reponer(c, aviso) }
    }

    private suspend fun intentar(c: Context, cuenta: CuentaNauta, nombre: String, ssid: String?) {
        for (i in 1..MAX_INTENTOS) {
            notificar(c, "Se cayó tu sesión Nauta", "Reconectando con $nombre (intento $i de $MAX_INTENTOS)…")
            delay(ESPERAS_MS[i - 1])
            if (limpiar(ssidActual) != limpiar(ssid)) { notificar(c, "Reconexión parada", "Cambiaste de Wi-Fi. Entra desde Nauta si quieres."); return }
            when (val r = runCatching { NautaDirecto.autenticar(c, cuenta) }.getOrNull()) {
                is ResultadoLogin.Conectado -> { notificar(c, "Nauta reconectada", "Volviste a entrar con $nombre."); return }
                is ResultadoLogin.Rechazado -> { notificar(c, "No se pudo reconectar", "ETECSA respondió: «${r.mensaje}»"); return }
                ResultadoLogin.SinCertificado -> { notificar(c, "No se pudo reconectar", "Entra desde Nauta con la ventana oficial."); return }
                else -> Unit
            }
        }
        notificar(c, "No se pudo reconectar", "Lo intenté $MAX_INTENTOS veces. Entra desde Nauta cuando quieras.")
    }

    private fun notificar(c: Context, titulo: String, texto: String) {
        val nm = NotificationManagerCompat.from(c)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Reconexión de Nauta", NotificationManager.IMPORTANCE_LOW))
        val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            PendingIntent.getActivity(c, 8, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(c, CANAL).setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo).setContentText(texto).setOnlyAlertOnce(true).setAutoCancel(true).setContentIntent(abrir).build()
        try { nm.notify(ID, n) } catch (_: SecurityException) { }
    }
}

/** Escucha la Wi-Fi solo mientras ARVIKO está en pantalla. */
@Composable
fun VigilanteReconexion() {
    val c = LocalContext.current.applicationContext
    val alcance = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val cb = if (Build.VERSION.SDK_INT >= 31) object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) = ReconexionNauta.alCambiarRed(c, alcance, caps)
        } else object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
                @Suppress("DEPRECATION")
                runCatching { c.getSystemService(android.net.wifi.WifiManager::class.java)?.connectionInfo?.ssid }.getOrNull()
                    ?.let { s -> ReconexionNauta.limpiar(s)?.let { ReconexionNauta.ssidActual = it } }
                ReconexionNauta.alCambiarRed(c, alcance, caps)
            }
        }
        val registrado = runCatching {
            cm?.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), cb)
        }.isSuccess
        onPauseOrDispose {
            if (registrado) runCatching { cm?.unregisterNetworkCallback(cb) }
            ReconexionNauta.parar(c)
        }
    }
}
