package org.arviko.connect.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.telephony.CellIdentityGsm
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellIdentityWcdma
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Marca
import org.arviko.connect.telefonia.Sims

data class Celda(val tecnologia: String, val id: Long, val area: Int?, val canal: Int?)

data class Senal(val nivel: Int?, val dbm: Int?)

private const val NO_DISPONIBLE = Int.MAX_VALUE

fun valor(v: Int): Int? = v.takeIf { it != NO_DISPONIBLE && it != Int.MIN_VALUE && it >= 0 }
fun valorLargo(v: Long): Long? = v.takeIf { it != Long.MAX_VALUE && it != NO_DISPONIBLE.toLong() && it >= 0 }

/** dBm fuera de -140..-30 es basura del módem (algunos dan 0 o 2147483647): se descarta. */
fun dbmValido(dbm: Int?): Int? = dbm?.takeIf { it in -140..-30 }

fun textoSenal(s: Senal?): String = when {
    s == null || s.nivel == null -> "Midiendo la señal…"
    s.nivel == 0 -> "Sin señal"
    else -> textoNivel(s.nivel) + (dbmValido(s.dbm)?.let { " · $it dBm" } ?: "")
}

fun lineasCelda(permisoUbicacion: Boolean, celda: Celda?): List<String> = when {
    !permisoUbicacion -> emptyList()
    celda == null -> listOf("Celda: Android no la da ahora mismo")
    else -> listOfNotNull(
        "Celda ${celda.tecnologia}: ${celda.id}",
        celda.area?.let { (if (celda.tecnologia == "4G" || celda.tecnologia == "5G") "TAC " else "LAC ") + it },
        celda.canal?.let { canal -> when (celda.tecnologia) { "4G" -> "EARFCN"; "3G" -> "UARFCN"; "5G" -> "NR-ARFCN"; else -> "ARFCN" } + " $canal" },
    )
}

internal fun celdaDe(info: CellInfo): Celda? = when (info) {
    is CellInfoLte -> info.cellIdentity.let { i: CellIdentityLte ->
        valor(i.ci)?.let { Celda("4G", it.toLong(), valor(i.tac), if (Build.VERSION.SDK_INT >= 24) valor(i.earfcn) else null) } }
    is CellInfoWcdma -> info.cellIdentity.let { i: CellIdentityWcdma ->
        valor(i.cid)?.let { Celda("3G", it.toLong(), valor(i.lac), if (Build.VERSION.SDK_INT >= 24) valor(i.uarfcn) else null) } }
    is CellInfoGsm -> info.cellIdentity.let { i: CellIdentityGsm ->
        valor(i.cid)?.let { Celda("2G", it.toLong(), valor(i.lac), if (Build.VERSION.SDK_INT >= 24) valor(i.arfcn) else null) } }
    else -> if (Build.VERSION.SDK_INT >= 29 && info is CellInfoNr) (info.cellIdentity as? CellIdentityNr)?.let { i ->
        valorLargo(i.nci)?.let { Celda("5G", it, valor(i.tac), valor(i.nrarfcn)) } } else null
}

private fun senalDe(s: SignalStrength): Senal = Senal(s.level,
    if (Build.VERSION.SDK_INT >= 29) s.cellSignalStrengths.firstOrNull()?.dbm else null)

@Suppress("MissingPermission")
private fun celdaActual(tm: TelephonyManager): Celda? =
    runCatching { tm.allCellInfo?.filter { it.isRegistered }?.firstNotNullOfOrNull(::celdaDe) }.getOrNull()

/**
 * Señal en vivo de cada SIM. Los escuchas se registran solo con la pantalla visible (onStart) y se quitan
 * en onStop: con la app en segundo plano no se gasta batería.
 */
@Composable
fun PantallaRed(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val col = MaterialTheme.colorScheme
    var vuelta by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { vuelta++; onPauseOrDispose { } }
    val estados = remember(vuelta) { leerRed(c) }
    val sims = remember(vuelta) { Sims.lista(c).ifEmpty { listOf(null) } }
    val senales = remember { mutableStateMapOf<Int, Senal>() }
    val celdas = remember { mutableStateMapOf<Int, Celda?>() }
    val ubicacion = concedido(c, Manifest.permission.ACCESS_FINE_LOCATION)
    val telefono = concedido(c, Manifest.permission.READ_PHONE_STATE)

    LifecycleStartEffect(vuelta) {
        val base = c.getSystemService(TelephonyManager::class.java)
        val quitar = sims.mapIndexedNotNull { i, s ->
            val tm = (if (s != null && s.subId >= 0) base?.createForSubscriptionId(s.subId) else base) ?: return@mapIndexedNotNull null
            val alCambiar = { ss: SignalStrength ->
                senales[i] = senalDe(ss)
                if (ubicacion) celdas[i] = celdaActual(tm)
            }
            runCatching { tm.signalStrength?.let(alCambiar) }
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener {
                    override fun onSignalStrengthsChanged(ss: SignalStrength) { alCambiar(ss) }
                }
                runCatching { tm.registerTelephonyCallback(c.mainExecutor, cb) }.getOrNull()?.let { { tm.unregisterTelephonyCallback(cb) } }
            } else {
                @Suppress("DEPRECATION")
                val l = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onSignalStrengthsChanged(ss: SignalStrength) { alCambiar(ss) }
                }
                @Suppress("DEPRECATION")
                runCatching { tm.listen(l, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS) }.getOrNull()
                    ?.let { @Suppress("DEPRECATION") { tm.listen(l, PhoneStateListener.LISTEN_NONE) } }
            }
        }
        onStopOrDispose { quitar.forEach { runCatching(it) } }
    }

    val pedirUbicacion = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { vuelta++ }
    val pedirTelefono = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { vuelta++ }

    Column(modifier) {
        Text(conexionActual(c)?.let { "Internet ahora por: $it" } ?: "Sin conexión a internet ahora mismo",
            style = MaterialTheme.typography.bodyMedium, color = col.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
        estados.forEachIndexed { i, r ->
            val senal = senales[i]
            Bloque(listOfNotNull(r.sim, r.operador).joinToString(" · "), Iconos.Senal, Modifier.padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Medidor(senal?.nivel, Modifier.size(width = 132.dp, height = 76.dp))
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(r.generacion ?: "Red móvil", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(textoSenal(senal), style = MaterialTheme.typography.bodyMedium, color = col.onSurfaceVariant)
                        r.datosEncendidos?.let { Text(if (it) "Datos móviles encendidos" else "Datos móviles apagados",
                            style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant) }
                    }
                }
                lineasCelda(ubicacion, celdas[i]).forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        if (!telefono) Aviso("Para ver si es 2G, 3G o 4G, permite el acceso al estado del teléfono.", "Permitir") {
            pedirTelefono.launch(Manifest.permission.READ_PHONE_STATE)
        }
        if (!ubicacion) Aviso("Para ver la celda a la que estás conectado, permite la ubicación.", "Permitir") {
            pedirUbicacion.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        TextButton(onClick = { org.arviko.connect.telefonia.abrirSeguro(c, android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS),
            "Abre Ajustes → Redes móviles en tu teléfono.") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ajustes de red del teléfono") }
    }
}

@Composable
private fun Aviso(texto: String, boton: String, accion: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton(onClick = accion, modifier = Modifier.heightIn(min = 48.dp)) { Text(boton) }
    }
}

@Composable
private fun Medidor(nivel: Int?, modifier: Modifier) {
    val fondo = MaterialTheme.colorScheme.surfaceContainerHighest
    val tono = when (nivel) { null, 0 -> MaterialTheme.colorScheme.outline; 1 -> ConnectTheme.estado.aviso; else -> Marca.Azul }
    val claro = Marca.Cian
    Box(modifier.semantics { contentDescription = textoNivel(nivel) }, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxWidth().padding(6.dp).size(120.dp, 64.dp)) {
            val grosor = 12.dp.toPx()
            val lado = minOf(size.width, size.height * 2) - grosor
            val esquina = Offset((size.width - lado) / 2, size.height - lado / 2 - grosor / 2)
            val trazo = Stroke(grosor, cap = StrokeCap.Round)
            drawArc(fondo, 180f, 180f, false, esquina, Size(lado, lado), style = trazo)
            val parte = ((nivel ?: 0).coerceIn(0, 4)) / 4f
            if (parte > 0f) drawArc(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(tono, claro)), 180f, 180f * parte, false,
                esquina, Size(lado, lado), style = trazo)
        }
        Text("${(nivel ?: 0).coerceIn(0, 4)}/4", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
