package org.arviko.connect.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota

/** Un permiso que ARVIKO usa de verdad, con su para qué en palabras sencillas. */
data class PermisoApp(val permiso: String, val titulo: String, val para: String, val acompanan: List<String> = emptyList()) {
    val pedidos get() = listOf(permiso) + acompanan
}

/** Solo los permisos de funciones que ya existen. Contactos no hace falta: el selector de Android basta. */
fun permisosApp(sdk: Int = Build.VERSION.SDK_INT): List<PermisoApp> = listOfNotNull(
    PermisoApp(Manifest.permission.CALL_PHONE, "Teléfono", "Consultar tu saldo y usar los servicios sin teclear códigos."),
    PermisoApp(Manifest.permission.READ_PHONE_STATE, "Estado del teléfono", "Ver tus SIM para elegir con cuál consultar si tienes dos."),
    if (sdk >= 33) PermisoApp(Manifest.permission.POST_NOTIFICATIONS, "Notificaciones",
        "Avisarte del día de recarga y del tiempo de Nauta.") else null,
    // Android 12+ exige pedir la aproximada junto a la precisa; sin la precisa no se ve el nombre de la Wi-Fi.
    PermisoApp(Manifest.permission.ACCESS_FINE_LOCATION, "Ubicación",
        "Saber si estás en el Wi-Fi de Nauta. Android solo deja ver el nombre de la red con este permiso. ARVIKO no guarda dónde estás.",
        listOf(Manifest.permission.ACCESS_COARSE_LOCATION)),
)

fun concedido(c: Context, permiso: String) = ContextCompat.checkSelfPermission(c, permiso) == PackageManager.PERMISSION_GRANTED

/** La pantalla de permisos sale una sola vez, al abrir la app por primera vez. */
object PrimerArranque {
    private fun prefs(c: Context) = c.getSharedPreferences("inicio", Context.MODE_PRIVATE)
    fun hecho(c: Context) = prefs(c).getBoolean("permisos_vistos", false)
    fun marcar(c: Context) = prefs(c).edit().putBoolean("permisos_vistos", true).apply()
}

/**
 * Bienvenida con la lista de permisos: cada uno con su interruptor. Luego Android los pregunta uno a
 * uno. La app funciona aunque se rechacen todos (lo que falte se hace a mano o se pide al usarlo).
 */
@Composable
fun PantallaPermisos(alTerminar: () -> Unit) {
    val c = LocalContext.current
    val lista = remember { permisosApp() }
    val elegidos = remember { mutableStateMapOf<String, Boolean>().apply { lista.forEach { put(it.permiso, true) } } }
    // Bienvenida en 3 pasos: qué hace ARVIKO → permisos → listo.
    var paso by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val terminar = { paso = 2 }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { terminar() }
    val colores = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    // «Saltar»: entra directo; los permisos se piden al usar cada cosa.
    val saltar = { PrimerArranque.marcar(c); alTerminar() }
    if (paso == 0) { PasoBienvenida({ paso = 1 }, saltar); return }
    if (paso == 2) { PasoListo { PrimerArranque.marcar(c); alTerminar() }; return }

    Surface(color = colores.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(e.l),
            verticalArrangement = Arrangement.spacedBy(e.m), horizontalAlignment = Alignment.CenterHorizontally) {
            CabeceraPaso(2, saltar)
            MascotaEntrada(EstadoMascota.GUINO, 96.dp)
            Text("Permisos de ARVIKO Connect", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text("Con ellos todo va con un toque. Acepta todos o solo los que quieras: la app funciona igual y lo que falte lo harás a mano.",
                style = MaterialTheme.typography.bodyMedium, color = colores.onSurfaceVariant, textAlign = TextAlign.Center)
            Surface(color = colores.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    lista.forEach { p ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .toggleable(elegidos[p.permiso] == true, role = Role.Switch) { elegidos[p.permiso] = it },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 12.dp, top = 8.dp, bottom = 8.dp)) {
                                Text(p.titulo, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(p.para, style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
                            }
                            Switch(elegidos[p.permiso] == true, onCheckedChange = null)
                        }
                    }
                }
            }
            Text("ARVIKO no hace llamadas, compras ni consultas por su cuenta: solo lo que tú toques.",
                style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant, textAlign = TextAlign.Center)
            BotonPrincipal(onClick = { pedir.launch(lista.flatMap { it.pedidos }.toTypedArray()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Permitir todos")
            }
            val solo = lista.filter { elegidos[it.permiso] == true }.flatMap { it.pedidos }
            OutlinedButton(onClick = { if (solo.isEmpty()) terminar() else pedir.launch(solo.toTypedArray()) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).pulsable()) { Text("Permitir los elegidos") }
            TextButton(onClick = terminar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ahora no") }
        }
    }
}

/** Ajustes → Permisos: estado real de cada uno y el camino a los ajustes de Android. */
@Composable
fun EstadoPermisos() {
    val c = LocalContext.current
    var vuelta by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { vuelta++; onPauseOrDispose { } }
    val colores = MaterialTheme.colorScheme
    val estado = ConnectTheme.estado
    Column {
        permisosApp().forEach { p ->
            val si = remember(vuelta) { concedido(c, p.permiso) }
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.titulo, style = MaterialTheme.typography.bodyLarge)
                    Text(p.para, style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
                    Text(if (si) "Concedido" else "Sin conceder", style = MaterialTheme.typography.labelMedium,
                        color = if (si) estado.bien else estado.aviso)
                }
                if (!si) TextButton(onClick = {
                    org.arviko.connect.telefonia.abrirSeguro(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", c.packageName, null)), "Abre Ajustes → Aplicaciones → ARVIKO Connect → Permisos.")
                }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Abrir ajustes") }
            }
        }
    }
}

@Composable
private fun CabeceraPaso(paso: Int, saltar: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Paso $paso de 3", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        if (saltar != null) TextButton(onClick = saltar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Saltar") }
    }
}

@Composable
private fun PasoBase(paso: Int, saltar: (() -> Unit)? = null, contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val e = ConnectTheme.espaciado
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(e.l),
            verticalArrangement = Arrangement.spacedBy(e.m), horizontalAlignment = Alignment.CenterHorizontally) {
            CabeceraPaso(paso, saltar)
            contenido()
        }
    }
}

@Composable
private fun PasoBienvenida(seguir: () -> Unit, saltar: () -> Unit) = PasoBase(1, saltar) {
    MascotaEntrada(EstadoMascota.ALEGRE, 128.dp)
    Text("¡Hola! Soy ARVIKO Connect", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text("Tu línea Cubacel y tu Nauta, a un toque:", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    listOf("Saldo, datos, minutos y SMS sin teclear códigos", "Compra planes: ETECSA te pide confirmar", "Transfiere saldo y recarga",
        "Entra al Wi-Fi Nauta o a tu Nauta Hogar").forEachIndexed { i, it ->
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().aparecer(i + 1)) {
            Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(14.dp))
        }
    }
    Text("Todo se guarda solo en este teléfono. ARVIKO no es una app oficial de ETECSA.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    BotonPrincipal(onClick = seguir, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Empezar") }
}

@Composable
private fun PasoListo(entrar: () -> Unit) = PasoBase(3) {
    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
        MascotaEntrada(EstadoMascota.CELEBRA, 128.dp)
        ConfetiPixel(1, Modifier.matchParentSize())
    }
    Text("¡Todo listo!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text("En Inicio, toca tu saldo o tus datos y ARVIKO pregunta a ETECSA. Si tienes dos SIM, elige cuál usar arriba.",
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Text("Los permisos se cambian cuando quieras en Más → Permisos.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    BotonPrincipal(onClick = entrar, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Ir a Inicio") }
}
