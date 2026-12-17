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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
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
        valor(i.ci)?.let { Celda("4G", it.toLong(), valor(i.tac), valor(i.earfcn)) } }
    is CellInfoWcdma -> info.cellIdentity.let { i: CellIdentityWcdma ->
        valor(i.cid)?.let { Celda("3G", it.toLong(), valor(i.lac), valor(i.uarfcn)) } }
    is CellInfoGsm -> info.cellIdentity.let { i: CellIdentityGsm ->
        valor(i.cid)?.let { Celda("2G", it.toLong(), valor(i.lac), valor(i.arfcn)) } }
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
            if (Build.VERSION.SDK_INT >= 28) runCatching { tm.signalStrength?.let(alCambiar) }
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
            Bloque(listOfNotNull(r.sim, r.operador).joinToString(" · "), Iconos.Senal, Modifier.padding(bottom = 12.dp).aparecer(i)) {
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
        Bloque("Gasto de datos por día", Iconos.Datos, Modifier.padding(bottom = 12.dp)) { GastoPorDia() }
        Bloque("Usar solo 4G", Iconos.Senal, Modifier.padding(bottom = 12.dp)) { Solo4G() }
        TextButton(onClick = { org.arviko.connect.telefonia.abrirSeguro(c, android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS),
            "Abre Ajustes → Redes móviles en tu teléfono.") }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ajustes de red del teléfono") }
    }
}

@Composable
private fun Aviso(texto: String, boton: String, accion: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton(onClick = accion, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text(boton) }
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

/** Pantallas de prueba de Android donde algunos teléfonos dejan elegir «solo LTE». No existen en todos. */
internal val MENUS_PRUEBA = listOf(
    "com.android.phone" to "com.android.phone.settings.RadioInfo",
    "com.android.settings" to "com.android.settings.RadioInfo",
    "com.android.settings" to "com.android.settings.Settings\$RadioInfoActivity",
)

internal val PASOS_4G = listOf(
    "Xiaomi, Redmi y POCO" to "Ajustes → Tarjetas SIM y redes móviles → toca tu SIM → Tipo de red preferido → Preferir 4G (o 4G/LTE).",
    "Samsung" to "Ajustes → Conexiones → Redes móviles → Modo de red → elige la opción que empieza por LTE.",
    "Otros (Motorola, Pixel, TCL…)" to "Ajustes → Red e internet (o Redes móviles) → SIM → Tipo de red preferido → 4G o LTE.",
)

/** true si se abrió alguna. Una app normal no puede cambiar el tipo de red: solo abrir la pantalla donde lo cambias tú. */
internal fun abrirMenuPruebas(c: android.content.Context): Boolean = MENUS_PRUEBA.any { (paquete, clase) ->
    runCatching { c.startActivity(android.content.Intent().setClassName(paquete, clase).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}

@Composable
private fun Solo4G() {
    val c = LocalContext.current
    var sinMenu by remember { mutableStateOf(false) }
    Text("ARVIKO no puede cambiar el tipo de red: Android no lo deja a ninguna app. Lo que sí hace es llevarte a donde lo cambias tú. " +
        "Usar solo 4G puede dejarte sin llamadas si tu zona no tiene 4G o tu línea no tiene VoLTE.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    androidx.compose.material3.FilledTonalButton(onClick = { sinMenu = !abrirMenuPruebas(c) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).pulsable()) { Text("Abrir el menú de pruebas") }
    Text(if (sinMenu) "Tu teléfono no tiene ese menú. Hazlo desde los Ajustes:" else "En el menú de pruebas, busca «Set Preferred Network Type» y elige «LTE only». Si no se abre:",
        style = MaterialTheme.typography.bodySmall, color = if (sinMenu) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp))
    PASOS_4G.forEach { (marca, pasos) ->
        Text(marca, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
        Text(pasos, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GastoPorDia() {
    val c = LocalContext.current
    var acceso by remember { mutableStateOf(org.arviko.connect.red.GastoDatos.tieneAcceso(c)) }
    var explicar by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { acceso = org.arviko.connect.red.GastoDatos.tieneAcceso(c); onPauseOrDispose { } }
    if (!acceso) {
        Text("Mira cuántos datos móviles y de Wi-Fi gastaste cada día de la última semana, y qué apps gastaron más hoy. Para eso Android pide que des a ARVIKO el «acceso de uso».",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.material3.FilledTonalButton(onClick = { explicar = true },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).pulsable()) { Text("Ver mi gasto") }
        if (explicar) androidx.compose.material3.AlertDialog(onDismissRequest = { explicar = false },
            title = { Text("Acceso de uso") },
            text = { Text("Android solo deja leer el gasto de datos con este permiso. ARVIKO lo usa únicamente para sumar los datos de cada día " +
                "y de cada app, solo cuando abres esta pantalla. No mira qué haces dentro de las apps ni envía nada. Se quita en el mismo sitio cuando quieras.\n\n" +
                "En la pantalla que se abre, busca ARVIKO Connect y activa el permiso.") },
            confirmButton = { TextButton(onClick = { explicar = false; org.arviko.connect.red.GastoDatos.pedirAcceso(c) },
                modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ir a Ajustes") } },
            dismissButton = { TextButton(onClick = { explicar = false }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ahora no") } })
        return
    }
    var dias by remember { mutableStateOf<List<org.arviko.connect.red.GastoDia>?>(null) }
    var apps by remember { mutableStateOf<List<org.arviko.connect.red.GastoApp>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(acceso) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            dias = org.arviko.connect.red.GastoDatos.ultimosDias(c)
            apps = org.arviko.connect.red.GastoDatos.porAppHoy(c)
        }
    }
    val lista = dias ?: run { Text("Sumando…", style = MaterialTheme.typography.bodySmall); return }
    if (lista.isEmpty()) { Text("Este teléfono no deja leer el gasto de datos.", style = MaterialTheme.typography.bodySmall); return }
    val tope = lista.maxOf { it.movilBytes + it.wifiBytes }.coerceAtLeast(1)
    val col = MaterialTheme.colorScheme
    val formato = java.time.format.DateTimeFormatter.ofPattern("EEE d", java.util.Locale.forLanguageTag("es"))
    lista.reversed().forEach { d ->
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) { }) {
            Row(Modifier.fillMaxWidth()) {
                Text(formato.format(d.dia), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("Móvil ${org.arviko.connect.red.GastoDatos.texto(d.movilBytes)} · Wi-Fi ${org.arviko.connect.red.GastoDatos.texto(d.wifiBytes)}",
                    style = MaterialTheme.typography.labelMedium, color = col.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp)) {
                val movil = d.movilBytes.toFloat() / tope; val wifi = d.wifiBytes.toFloat() / tope
                if (movil > 0f) Box(Modifier.weight(movil).fillMaxHeight().background(Marca.Azul, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)))
                if (wifi > 0f) Box(Modifier.weight(wifi).fillMaxHeight().background(Marca.Cian, androidx.compose.foundation.shape.RoundedCornerShape(4.dp)))
                val resto = 1f - movil - wifi
                if (resto > 0f) Box(Modifier.weight(resto))
            }
        }
    }
    Text("Azul: datos móviles. Cian: Wi-Fi. Cuenta Android, no ETECSA: puede no coincidir del todo con lo que te descuentan.",
        style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    if (apps.isNotEmpty()) {
        Text("Hoy, datos móviles por app", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
        apps.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).semantics(mergeDescendants = true) { }) {
                Text(a.nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                Text(org.arviko.connect.red.GastoDatos.texto(a.bytes), style = MaterialTheme.typography.bodyMedium, color = col.onSurfaceVariant)
            }
        }
    }
}
