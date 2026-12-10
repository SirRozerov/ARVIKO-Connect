package org.arviko.connect.ui

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.arviko.connect.datos.TipoCuenta

sealed interface EstadoWifi {
    data object SinWifi : EstadoWifi
    data object SinPermiso : EstadoWifi
    data object SoloAproximada : EstadoWifi
    data object UbicacionApagada : EstadoWifi
    data object Desconocida : EstadoWifi
    data class Conocida(val ssid: String) : EstadoWifi
}

/**
 * Orden de las comprobaciones: con el SSID en la mano no hace falta pedir nada más. Si no llega aunque
 * todo esté concedido, «Wi-Fi conectada» sin aviso: el aviso no puede quedarse para siempre (fallo de la 0.2.0).
 */
fun estadoWifi(hayWifi: Boolean, precisa: Boolean, aproximada: Boolean, ubicacionActiva: Boolean, ssid: String?): EstadoWifi {
    val nombre = ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
    return when {
        !hayWifi -> EstadoWifi.SinWifi
        nombre != null -> EstadoWifi.Conocida(nombre)
        !precisa && !aproximada -> EstadoWifi.SinPermiso
        !precisa -> EstadoWifi.SoloAproximada
        !ubicacionActiva -> EstadoWifi.UbicacionApagada
        else -> EstadoWifi.Desconocida
    }
}

fun tipoDeWifi(e: EstadoWifi): TipoCuenta? = (e as? EstadoWifi.Conocida)?.ssid?.let {
    when {
        it.startsWith("nauta_hogar", ignoreCase = true) -> TipoCuenta.HOGAR
        it.startsWith("WIFI_ETECSA", ignoreCase = true) -> TipoCuenta.WIFI
        else -> null
    }
}

fun textoWifi(e: EstadoWifi): String = when (e) {
    EstadoWifi.SinWifi -> "No estás conectado a una Wi-Fi"
    EstadoWifi.SinPermiso -> "Para saber en qué red estás, permite la ubicación"
    EstadoWifi.SoloAproximada -> "Para ver el nombre de la red, Android pide la ubicación precisa"
    EstadoWifi.UbicacionApagada -> "Activa la ubicación del teléfono para ver el nombre de la red"
    EstadoWifi.Desconocida -> "Wi-Fi conectada"
    is EstadoWifi.Conocida -> when (tipoDeWifi(e)) {
        TipoCuenta.HOGAR -> "Estás en tu Nauta Hogar (${e.ssid})"
        TipoCuenta.WIFI -> "Estás en WIFI_ETECSA"
        null -> "Estás en la Wi-Fi «${e.ssid}»"
    }
}


private fun ubicacionActiva(c: Context): Boolean = runCatching {
    val lm = c.getSystemService(android.location.LocationManager::class.java)
    if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled else true
}.getOrDefault(true)

@Suppress("DEPRECATION")
private fun ssidAntiguo(c: Context): String? =
    runCatching { c.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)?.connectionInfo?.ssid }.getOrNull()

/**
 * Se escucha la red Wi-Fi (no la red por defecto): con una VPN activa, la de por defecto es la VPN y no
 * trae el nombre. En Android 12+ el nombre solo llega por este callback con FLAG_INCLUDE_LOCATION_INFO;
 * WifiManager.connectionInfo devuelve «<unknown ssid>» aunque haya permiso. Se vuelve a registrar al
 * volver a la app, porque el permiso se comprueba al registrar.
 */
@Composable
fun rememberEstadoWifi(): Pair<EstadoWifi, () -> Unit> {
    val c = LocalContext.current
    var vuelta by remember { mutableIntStateOf(0) }
    var hayWifi by remember { mutableStateOf(org.arviko.connect.nauta.NautaDirecto.redWifi(c) != null) }
    var ssid by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) { vuelta++; onPauseOrDispose { } }
    DisposableEffect(vuelta) {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        hayWifi = org.arviko.connect.nauta.NautaDirecto.redWifi(c) != null
        ssid = if (Build.VERSION.SDK_INT < 31) ssidAntiguo(c) else null
        val cb = if (Build.VERSION.SDK_INT >= 31) object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
                hayWifi = true
                (caps.transportInfo as? WifiInfo)?.ssid?.let { ssid = it }
            }
            override fun onLost(n: Network) { hayWifi = org.arviko.connect.nauta.NautaDirecto.redWifi(c) != null; ssid = null }
        } else object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: Network) { hayWifi = true; ssid = ssidAntiguo(c) }
            override fun onLost(n: Network) { hayWifi = org.arviko.connect.nauta.NautaDirecto.redWifi(c) != null; ssid = null }
        }
        val registrado = runCatching {
            cm?.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), cb)
        }.isSuccess
        onDispose { if (registrado) runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    val estado = estadoWifi(hayWifi, concedido(c, Manifest.permission.ACCESS_FINE_LOCATION),
        concedido(c, Manifest.permission.ACCESS_COARSE_LOCATION), ubicacionActiva(c), ssid)
    return estado to { vuelta++ }
}
