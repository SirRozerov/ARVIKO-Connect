package org.arviko.connect.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.telefonia.Sims

/** Cómo está la red de una SIM ahora mismo. null = no se sabe (sin permiso o sin dato). */
data class EstadoRed(val sim: String, val operador: String?, val generacion: String?, val nivel: Int?, val datosEncendidos: Boolean?)

/** Tipo de red de Android → «2G», «3G», «4G», «5G». */
fun generacion(tipo: Int): String? = when (tipo) {
    TelephonyManager.NETWORK_TYPE_GPRS, TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_CDMA,
    TelephonyManager.NETWORK_TYPE_1xRTT, TelephonyManager.NETWORK_TYPE_IDEN, TelephonyManager.NETWORK_TYPE_GSM -> "2G"
    TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_EVDO_0, TelephonyManager.NETWORK_TYPE_EVDO_A,
    TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_HSUPA, TelephonyManager.NETWORK_TYPE_HSPA,
    TelephonyManager.NETWORK_TYPE_EVDO_B, TelephonyManager.NETWORK_TYPE_EHRPD, TelephonyManager.NETWORK_TYPE_HSPAP,
    TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
    TelephonyManager.NETWORK_TYPE_LTE, TelephonyManager.NETWORK_TYPE_IWLAN -> "4G"
    TelephonyManager.NETWORK_TYPE_NR -> "5G"
    else -> null
}

fun textoNivel(nivel: Int?): String = when (nivel) {
    null -> "Señal: no disponible"
    0 -> "Sin señal"
    1 -> "Señal débil"
    2 -> "Señal regular"
    3 -> "Señal buena"
    else -> "Señal excelente"
}

/** Lee el estado sin pedir permisos nuevos: con «Teléfono» concedido se sabe además el tipo de red. */
@Suppress("MissingPermission")
fun leerRed(c: Context): List<EstadoRed> {
    val base = c.getSystemService(TelephonyManager::class.java) ?: return emptyList()
    val conTelefono = c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    val sims = Sims.lista(c).ifEmpty { listOf(null) }
    return sims.map { s ->
        val tm = if (s != null && s.subId >= 0) base.createForSubscriptionId(s.subId) else base
        EstadoRed(
            sim = s?.let { if (sims.size > 1) "SIM ${it.ranura}" else it.nombre } ?: "Tu línea",
            operador = tm.networkOperatorName.takeIf { it.isNotBlank() },
            generacion = if (conTelefono) runCatching { generacion(tm.dataNetworkType) }.getOrNull() else null,
            nivel = if (Build.VERSION.SDK_INT >= 28) runCatching { tm.signalStrength?.level }.getOrNull() else null,
            datosEncendidos = runCatching { tm.isDataEnabled }.getOrNull(),
        )
    }
}

/** Por dónde sale internet ahora: «Wi-Fi», «Datos móviles» o null. */
fun conexionActual(c: Context): String? {
    val cm = c.getSystemService(ConnectivityManager::class.java) ?: return null
    val cap = cm.getNetworkCapabilities(cm.activeNetwork ?: return null) ?: return null
    return when {
        cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Datos móviles"
        else -> "Otra red"
    }
}

@Composable
fun TuRed(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    var estados by remember { mutableStateOf(leerRed(c)) }
    var conexion by remember { mutableStateOf(conexionActual(c)) }
    LifecycleResumeEffect(Unit) { estados = leerRed(c); conexion = conexionActual(c); onPauseOrDispose { } }
    val col = MaterialTheme.colorScheme
    Bloque("Tu red", Iconos.Wifi, modifier) {
        Text(conexion?.let { "Internet ahora por: $it" } ?: "Sin conexión a internet ahora mismo",
            style = MaterialTheme.typography.bodyMedium)
        estados.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Barras(r.nivel)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(listOfNotNull(r.sim, r.operador, r.generacion).joinToString(" · "), style = MaterialTheme.typography.titleSmall)
                    Text(textoNivel(r.nivel) + when (r.datosEncendidos) {
                        true -> " · datos móviles encendidos"; false -> " · datos móviles apagados"; null -> ""
                    }, style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant)
                }
            }
        }
        if (estados.any { it.generacion == null }) Text("Para ver si es 2G, 3G o 4G, da el permiso «Estado del teléfono» en Más → Alertas y permisos.",
            style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            TextButton(onClick = { estados = leerRed(c); conexion = conexionActual(c) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Actualizar") }
            TextButton(onClick = { org.arviko.connect.telefonia.abrirSeguro(c, android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS), "Abre Ajustes → Redes móviles en tu teléfono.") },
                modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ajustes de red") }
        }
    }
}

@Composable
private fun Barras(nivel: Int?) {
    val lleno = ConnectTheme.estado.bien
    val vacio = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(28.dp).semantics { contentDescription = textoNivel(nivel) }) {
        val ancho = size.width / 5
        (0 until 4).forEach { i ->
            val alto = size.height * (i + 1) / 4
            drawRoundRect(if (nivel != null && i < nivel) lleno else vacio, Offset(i * ancho * 1.3f, size.height - alto),
                Size(ancho, alto), CornerRadius(3f, 3f))
        }
    }
}
