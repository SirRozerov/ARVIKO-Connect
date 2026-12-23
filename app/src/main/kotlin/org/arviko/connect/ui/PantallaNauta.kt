package org.arviko.connect.ui

import androidx.compose.foundation.layout.width
import org.arviko.connect.core.designsystem.esNegroPuro
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import org.arviko.connect.core.designsystem.Marca
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SegmentedButton
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.combinedClickable
import android.Manifest
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.animation.togetherWith
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.catalog.CategoriaPlan
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.MiNautaHogar
import org.arviko.connect.datos.RepositorioNauta
import org.arviko.connect.datos.TipoCuenta
import org.arviko.connect.datos.UsuarioNauta
import org.arviko.connect.datos.proximoPago
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale


private enum class PanelNauta { CONTADOR, HOGAR, MAS }

/** Cuenta que se está editando (null = cerrada; id null = nueva). */
private data class Edicion(val id: String?, val usuario: String, val alias: String, val tipo: TipoCuenta)

/**
 * Nauta: cuentas guardadas (contraseña cifrada), acceso a la ventana oficial y al Portal Nauta,
 * contador de la sesión y «Mi Nauta Hogar». ARVIKO no inicia sesión por ti (todavía): abre la
 * ventana oficial de ETECSA.
 */
@Composable
fun PantallaNauta(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val vista = LocalInspectionMode.current
    val repo = remember { if (vista) null else RepositorioNauta.de(contexto) }
    val cuentas by remember { repo?.cuentas ?: flowOf(emptyList()) }.collectAsState(emptyList())
    val hogar by remember { repo?.hogar ?: flowOf(null) }.collectAsState(null)
    var edicion by remember { mutableStateOf<Edicion?>(null) }
    val e = ConnectTheme.espaciado

    edicion?.let { ed ->
        FormularioCuenta(ed, repo, modifier) { edicion = null }
        return
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        NautaWifi(cuentas, repo, { edicion = it }, hogar)
        BloqueHistorialNauta()
    }
}

internal fun nombreTipo(t: TipoCuenta) = if (t == TipoCuenta.HOGAR) "Nauta Hogar" else "Wi-Fi ETECSA"

private val catalogo by lazy { CargadorCatalogo.incluido() }
private fun url(id: String, otra: String) = catalogo.urlsOficiales.firstOrNull { it.id == id }?.url ?: otra

fun abrirWeb(c: Context, url: String) =
    org.arviko.connect.telefonia.abrirSeguro(c, Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Instala un navegador para abrir esta página.")

/** La última cuenta con la que se autenticó: queda elegida la próxima vez. */
internal fun ultimaCuenta(c: Context): String? = c.getSharedPreferences("nauta_ui", Context.MODE_PRIVATE).getString("ultima", null)
private fun guardarUltima(c: Context, id: String) = c.getSharedPreferences("nauta_ui", Context.MODE_PRIVATE).edit()
    .putString("ultima", id).putLong("uso_$id", System.currentTimeMillis()).apply()
/** Cuándo se usó por última vez cada cuenta en este teléfono (0 = nunca). */
private fun ultimoUso(c: Context, id: String): Long = c.getSharedPreferences("nauta_ui", Context.MODE_PRIVATE).getLong("uso_$id", 0L)

/**
 * Wi-Fi en dos toques: eliges la cuenta y pulsas «Conectar». Con sesión abierta, el mismo sitio
 * enseña el tiempo y «Cerrar sesión». Editar o borrar: mantener pulsada la cuenta. Lo demás, en «Más opciones».
 */
@Composable
private fun NautaWifi(cuentas: List<CuentaNauta>, repo: RepositorioNauta?, editar: (Edicion) -> Unit, hogar: MiNautaHogar?) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    val contexto = LocalContext.current
    val sesion = rememberSesionDirecta()
    var elegida by rememberSaveable { mutableStateOf(ultimaCuenta(contexto)) }
    // Si se sabe la red (nauta_Hogar_* o WIFI_ETECSA), primero las cuentas de ese tipo.
    val (estadoWifi, releerRed) = rememberEstadoWifi()
    val red = tipoDeWifi(estadoWifi)
    val usables = cuentas.filter { it.tipo == TipoCuenta.WIFI || it.tipo == TipoCuenta.HOGAR }.sortedBy { if (red != null && it.tipo == red) 0 else 1 }
    val actual = usables.firstOrNull { it.id == elegida } ?: usables.firstOrNull()
    var borrando by remember { mutableStateOf<CuentaNauta?>(null) }
    var conectando by remember { mutableStateOf<CuentaNauta?>(null) }
    var menuDe by remember { mutableStateOf<String?>(null) }
    var panel by rememberSaveable { mutableStateOf<PanelNauta?>(null) }
    fun alternar(p: PanelNauta) { panel = if (panel == p) null else p }
    val ventanita = rememberControlVentanita()
    // Con bloqueo activo, editar o borrar una cuenta pide el PIN antes.
    var trasPin by remember { mutableStateOf<(() -> Unit)?>(null) }
    trasPin?.let { accion -> ConfirmarPin("Para cambiar tus cuentas Nauta", { trasPin = null }) { trasPin = null; accion() } }
    val alcance = rememberCoroutineScope()

    if (sesion.cuenta != null) {
        val enSesion = usables.firstOrNull { it.id == sesion.id }
        EstadoSesionDirecta(sesion, enSesion?.usuario, red ?: enSesion?.tipo, ventanita, Modifier.aparecer(0))
    }
    DialogoCierre(sesion, alcance)
    if (sesion.cuenta == null) Column(Modifier.aparecer(0)) {
        val textoDeRed = textoWifi(estadoWifi)
        val pedirUbicacion = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { releerRed() }
        val accion: Pair<String, () -> Unit>? = when (estadoWifi) {
            EstadoWifi.SinPermiso -> "Permitir" to {
                pedirUbicacion.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            EstadoWifi.SoloAproximada -> "Ajustes" to {
                org.arviko.connect.telefonia.abrirSeguro(contexto, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", contexto.packageName, null)), "Abre Ajustes → Aplicaciones → ARVIKO Connect → Permisos → Ubicación.")
            }
            EstadoWifi.UbicacionApagada -> "Activar" to {
                org.arviko.connect.telefonia.abrirSeguro(contexto, Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                    "Activa la ubicación desde los ajustes rápidos del teléfono.")
            }
            else -> null
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 32.dp)) {
            Box(Modifier.size(8.dp).background(if (accion != null || estadoWifi == EstadoWifi.SinWifi) c.outline else ConnectTheme.estado.bien, CircleShape))
            Text(textoDeRed, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 8.dp))
            accion?.let { (texto, hacer) -> TextButton(onClick = hacer, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text(texto) } }
        }
        TituloLista(when (red) { TipoCuenta.HOGAR -> "Tus cuentas · Nauta Hogar"; TipoCuenta.WIFI -> "Tus cuentas · Wi-Fi ETECSA"; else -> "Tus cuentas" },
            accion = "Agregar cuenta".takeIf { usables.isNotEmpty() }) { editar(Edicion(null, "", "", TipoCuenta.WIFI)) }
        if (usables.isEmpty()) ListaPlana {
            FilaPlana("Añade tu cuenta Nauta", detalle = "Nauta, nacional o Nauta Plus. La contraseña queda cifrada en este teléfono.",
                icono = Iconos.Wifi, alTocar = { editar(Edicion(null, "", "", TipoCuenta.WIFI)) }) { FlechaFila() }
        }
        else ListaPlana(Modifier.selectableGroup()) {
            usables.forEach { cuenta ->
                val si = cuenta.id == actual?.id
                val uso = remember(cuenta.id) { ultimoUso(contexto, cuenta.id) }
                Box {
                    FilaPlana(cuenta.alias.ifBlank { "Cuenta Nauta" }, Modifier.combinedClickable(role = Role.RadioButton, onLongClick = { menuDe = cuenta.id },
                        onLongClickLabel = "Editar o borrar") { elegida = cuenta.id }.semantics { selected = si },
                        detalle = usuarioOculto(cuenta.usuario) + "\n" + if (!cuenta.tieneContrasena) "Sin contraseña: mantén pulsado para añadirla"
                            else nombreTipo(cuenta.tipo) + if (uso > 0) " · usada ${org.arviko.connect.datos.antiguedad(uso, System.currentTimeMillis())}" else "",
                        icono = if (cuenta.tipo == TipoCuenta.HOGAR) Iconos.Inicio else Iconos.Wifi, elegida = si) {
                        androidx.compose.animation.AnimatedVisibility(si) {
                            Text("✓", color = c.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    androidx.compose.material3.DropdownMenu(expanded = menuDe == cuenta.id, onDismissRequest = { menuDe = null }) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Editar") }, onClick = {
                            menuDe = null; trasPin = { editar(Edicion(cuenta.id, cuenta.usuario, cuenta.alias, cuenta.tipo)) } })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Borrar", color = c.error) }, onClick = {
                            menuDe = null; trasPin = { borrando = cuenta } })
                    }
                }
            }
        }
        BotonPlano("Conectar", Modifier.fillMaxWidth().padding(top = 8.dp), Iconos.Wifi, activo = actual?.tieneContrasena == true, principal = true) {
            actual?.let { guardarUltima(contexto, it.id); conectando = it }
        }
        RejillaAccesos(listOf(
            Triple(if (ventanita.activa) "Quitar ventanita" else "Ventanita", Iconos.Senal) { ventanita.poner(!ventanita.activa) },
            Triple("Contador", Iconos.Reloj) { alternar(PanelNauta.CONTADOR) },
            Triple("Nauta Hogar", Iconos.Inicio) { alternar(PanelNauta.HOGAR) },
            Triple(if (panel == PanelNauta.MAS) "Menos opciones" else "Más opciones", Iconos.Mas) { alternar(PanelNauta.MAS) },
        ), Modifier.padding(top = 8.dp))
    } else ListaPlana {
        FilaPlana("Nauta Hogar", detalle = "Pagar, consultar y tu día de pago", icono = Iconos.Inicio, alTocar = { alternar(PanelNauta.HOGAR) }) { FlechaFila() }
        FilaPlana(if (panel == PanelNauta.MAS) "Menos opciones" else "Más opciones", detalle = "Ventana oficial y rellenar la contraseña", icono = Iconos.Mas,
            alTocar = { alternar(PanelNauta.MAS) }) { FlechaFila() }
    }
    DialogoPermisoVentanita(ventanita)
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    androidx.compose.animation.AnimatedContent(panel, label = "panel", transitionSpec = {
        if (quieta) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
        else androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut()
    }) { p ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(e.m)) {
            when (p) {
                null -> {}
                PanelNauta.CONTADOR -> if (sesion.cuenta == null) ContadorDeSesion()
                PanelNauta.HOGAR -> NautaHogar(hogar, repo)
                PanelNauta.MAS -> {
                    Bloque("Ventana oficial", Iconos.Wifi) {
                        Text("Si prefieres entrar tú en la web de ETECSA. ARVIKO no ve tu contraseña allí.",
                            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        BotonPlano("Abrir ventana oficial", Modifier.fillMaxWidth().padding(top = e.s)) {
                            abrirWeb(contexto, url("portal_wifi", "https://secure.etecsa.net:8443")) }
                        BotonPlano("Gestionar en el Portal Nauta", Modifier.fillMaxWidth().padding(top = e.s)) {
                            abrirWeb(contexto, url("portal_nauta", "https://www.nauta.cu")) }
                    }
                    Autocompletado()
                }
            }
        }
    }

    conectando?.let { cuenta ->
        DialogoAutenticar(cuenta, sesion, { conectando = null }) {
            conectando = null
            abrirWeb(contexto, url("portal_wifi", "https://secure.etecsa.net:8443"))
        }
    }
    borrando?.let { cuenta ->
        AlertDialog(onDismissRequest = { borrando = null },
            title = { Text("¿Borrar «${cuenta.alias.ifBlank { cuenta.usuario }}»?") },
            text = { Text("Se borra de este teléfono con su contraseña. Tu cuenta en ETECSA no cambia.") },
            confirmButton = { TextButton(onClick = { alcance.launch { repo?.borrar(cuenta.id) }; borrando = null },
                modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Borrar", color = c.error) } },
            dismissButton = { TextButton(onClick = { borrando = null }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
    }
}

/** «He iniciado sesión» → cronómetro en la app y notificación fija con el tiempo. */
@Composable
private fun ContadorDeSesion(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val vista = LocalInspectionMode.current
    var inicio by remember { mutableStateOf(if (vista) null else ContadorSesion.inicio(contexto)) }
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val empezar = { ContadorSesion.iniciar(contexto); inicio = ContadorSesion.inicio(contexto) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { empezar() }
    LaunchedEffect(inicio) {
        while (inicio != null) { ahora = System.currentTimeMillis(); delay(1000) }
    }
    Bloque("Contador de sesión", Iconos.Reloj, modifier) {
        val desde = inicio
        if (desde == null) {
            Text("Cuando entres en la ventana oficial, pulsa aquí y ARVIKO contará el tiempo.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            BotonPrincipal(onClick = {
                val falta = Build.VERSION.SDK_INT >= 33 &&
                    contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                if (falta) permiso.launch(Manifest.permission.POST_NOTIFICATIONS) else empezar()
            }, modifier = Modifier.fillMaxWidth().padding(top = ConnectTheme.espaciado.s).heightIn(min = 48.dp)) { Text("He iniciado sesión") }
        } else {
            val s = ((ahora - desde) / 1000).coerceAtLeast(0)
            Text("%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.Bold)
            Text("Cierra la sesión en la ventana oficial: si no, el tiempo sigue corriendo.",
                style = MaterialTheme.typography.bodySmall, color = ConnectTheme.estado.aviso)
            OutlinedButton(onClick = { ContadorSesion.terminar(contexto); inicio = null },
                modifier = Modifier.fillMaxWidth().padding(top = ConnectTheme.espaciado.s).heightIn(min = 48.dp).pulsable()) { Text("Ya cerré la sesión") }
        }
    }
}

private fun Context.actividad(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.actividad()
    else -> null
}

/** Añadir o editar una cuenta. Mientras está abierto, Android no deja hacer capturas (FLAG_SECURE). */
@Composable
private fun FormularioCuenta(ed: Edicion, repo: RepositorioNauta?, modifier: Modifier, cerrar: () -> Unit) {
    val contexto = LocalContext.current
    DisposableEffect(Unit) {
        val ventana = contexto.actividad()?.window
        ventana?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            ventana?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            // Con PIN, la app entera sigue sin capturas.
            (contexto.actividad() as? org.arviko.connect.MainActivity)?.protegerPantalla()
        }
    }
    BackHandler(onBack = cerrar)
    var usuario by rememberSaveable { mutableStateOf(ed.usuario) }
    var alias by rememberSaveable { mutableStateOf(ed.alias) }
    var tipo by rememberSaveable { mutableStateOf(ed.tipo) }
    // La contraseña NO va en rememberSaveable: no debe guardarse en el estado de la actividad.
    var contrasena by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    val e = ConnectTheme.espaciado

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado(if (ed.id == null) "Añadir cuenta" else "Editar cuenta", subtitulo = "Nauta")
        OutlinedTextField(usuario, { usuario = it; error = null }, label = { Text("Usuario Nauta") },
            supportingText = {
                val t = UsuarioNauta.tipo(usuario)
                Text(when {
                    usuario.isBlank() -> "Nauta, Nauta nacional o Nauta Plus"
                    t != null -> t
                    UsuarioNauta.valido(usuario) -> "Revisa el usuario: no parece de Nauta"
                    else -> "Escribe el usuario completo, con @"
                }, color = if (usuario.isNotBlank() && t == null) ConnectTheme.estado.aviso else MaterialTheme.colorScheme.onSurfaceVariant)
            },
            singleLine = true, isError = error != null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(alias, { alias = it }, label = { Text("Nombre para reconocerla (opcional)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(contrasena, { contrasena = it },
            label = { Text(if (ed.id == null) "Contraseña (opcional)" else "Contraseña nueva (vacía: no cambia)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth())
        Text("Tipo de cuenta", style = MaterialTheme.typography.labelLarge)
        ListaPlana(Modifier.selectableGroup()) {
            listOf(Triple(TipoCuenta.WIFI, "Nauta (Wi-Fi ETECSA)", "Para las zonas Wi-Fi públicas (WIFI_ETECSA)."),
                Triple(TipoCuenta.HOGAR, "Nauta Hogar", "Para la Wi-Fi de tu casa (nauta_Hogar_…).")).forEach { (t, titulo, frase) ->
                val si = tipo == t
                FilaPlana(titulo, Modifier.selectable(si, role = Role.RadioButton) { tipo = t }, frase,
                    if (t == TipoCuenta.HOGAR) Iconos.Inicio else Iconos.Wifi, elegida = si) { RadioButton(si, onClick = null) }
            }
        }
        Text("La contraseña se cifra con la llave segura de Android y no sale de este teléfono.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(e.s)) {
            OutlinedButton(onClick = cerrar, modifier = Modifier.weight(1f).heightIn(min = 48.dp).pulsable()) { Text("Cancelar") }
            BotonPrincipal(onClick = {
                if (!UsuarioNauta.valido(usuario)) { error = "Escribe tu usuario Nauta completo, con @ y su dominio"; return@BotonPrincipal }
                val clave = if (contrasena.isEmpty()) null else contrasena.toCharArray()
                contrasena = ""
                alcance.launch { repo?.guardar(ed.id, usuario, alias, tipo, clave); cerrar() }
            }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Guardar") }
        }
    }
}

private val FECHA = FECHA_LARGA

@Composable
private fun NautaHogar(hogar: MiNautaHogar?, repo: RepositorioNauta?) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val planes = remember { catalogo.planes.filter { it.categoria == CategoriaPlan.HOGAR && it.verificado } }
    var editando by rememberSaveable { mutableStateOf(false) }

    Bloque("Nauta Hogar: pagar y consultar", Iconos.Inicio) {
        Text("Las horas y los planes de Nauta Hogar se pagan en Transfermóvil o en Servicios en Línea, no en ARVIKO.",
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = e.s))
        Etiqueta("Datos introducidos por ti", c.surfaceContainerHighest, c.onSurfaceVariant, Iconos.Info)
        val plan = planes.firstOrNull { it.id == hogar?.planId }
        if (!editando && plan != null) {
            Text(plan.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = e.s))
            Text("${precioTexto(plan.precio)} CUP al mes", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            hogar?.diaPago?.let { dia ->
                val hoy = LocalDate.now()
                val pago = proximoPago(hoy, dia)
                val faltan = ChronoUnit.DAYS.between(hoy, pago)
                Text(if (faltan == 0L) "Hoy toca pagar" else "Próximo pago: ${pago.format(FECHA)} (faltan $faltan días)",
                    style = MaterialTheme.typography.titleSmall, color = c.secondary, modifier = Modifier.padding(top = e.xs))
            }
            OutlinedButton(onClick = { editando = true }, modifier = Modifier.fillMaxWidth().padding(top = e.s).heightIn(min = 48.dp).pulsable()) {
                Text("Cambiar")
            }
        } else {
            var elegido by rememberSaveable { mutableStateOf(hogar?.planId) }
            var dia by rememberSaveable { mutableStateOf(hogar?.diaPago?.toString() ?: "") }
            Text("Tu plan", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(top = e.s))
            planes.forEach { p ->
                FilterChip(selected = elegido == p.id, onClick = { elegido = p.id },
                    label = { Text("${p.nombre} · ${precioTexto(p.precio)} CUP") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).pulsable())
            }
            OutlinedTextField(dia, { dia = it.filter(Char::isDigit).take(2) }, label = { Text("Día del mes en que pagas (1 a 31)") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            val diaValido = dia.toIntOrNull()?.takeIf { it in 1..31 }
            BotonPrincipal(onClick = { alcance.launch { repo?.guardarHogar(elegido, diaValido) }; editando = false },
                enabled = elegido != null && (dia.isEmpty() || diaValido != null),
                modifier = Modifier.fillMaxWidth().padding(top = e.s).heightIn(min = 48.dp)) { Text("Guardar") }
        }
    }

    Bloque("Canales oficiales", Iconos.Info, Modifier.aparecer(1)) {
        Text("Paga o cambia tu plan en los canales de ETECSA: Portal Nauta, Transfermóvil, EnZona u oficina comercial.",
            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        BotonPrincipal(onClick = { abrirWeb(contexto, url("portal_nauta", "https://www.nauta.cu")) },
            modifier = Modifier.fillMaxWidth().padding(top = e.s).heightIn(min = 48.dp)) { Text("Ir al Portal Nauta") }
        OutlinedButton(onClick = { abrirWeb(contexto, url("etecsa_hogar", "https://www.etecsa.cu")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).pulsable()) { Text("Ver planes de Nauta Hogar") }
    }
}

/** ¿Está ARVIKO elegido como autocompletado de Android? */
private fun autocompletadoActivo(c: Context): Boolean = runCatching {
    c.getSystemService(android.view.autofill.AutofillManager::class.java)?.hasEnabledAutofillServices() == true
}.getOrDefault(false)

private fun pedirAutocompletado(c: Context) = runCatching {
    org.arviko.connect.telefonia.abrirSeguro(c, Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, android.net.Uri.parse("package:" + c.packageName)),
        "Este teléfono no deja elegir el autocompletado.")
}

/** Guía corta para activar el autocompletado de ARVIKO (rellena usuario y contraseña en la ventana oficial). */
@Composable
private fun Autocompletado(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    var activo by remember { mutableStateOf(autocompletadoActivo(contexto)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { activo = autocompletadoActivo(contexto); onPauseOrDispose { } }
    Bloque("Rellenar la contraseña sola", Iconos.Candado, modifier) {
        if (activo) {
            Text("Activado. En la ventana oficial de ETECSA toca el campo de usuario y elige tu cuenta de ARVIKO.",
                style = MaterialTheme.typography.bodyMedium, color = ConnectTheme.estado.bien)
        } else {
            Text("Activa el autocompletado de ARVIKO y no tendrás que escribir la contraseña. Solo funciona en la ventana oficial de ETECSA.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Android: Ajustes → Contraseñas y autocompletado → Servicio de autocompletado → ARVIKO Connect.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
            OutlinedButton(onClick = { pedirAutocompletado(contexto) },
                modifier = Modifier.fillMaxWidth().padding(top = ConnectTheme.espaciado.s).heightIn(min = 48.dp).pulsable()) { Text("Activar autocompletado") }
        }
    }
}

/** Lo que pasó al cerrar, si no fue bien. El portal es el último recurso, con el aviso de que puede no dejar salir. */
@Composable
internal fun DialogoCierre(s: SesionDirecta, alcance: kotlinx.coroutines.CoroutineScope) {
    val r = s.cierre ?: return
    val contexto = LocalContext.current
    val reintentar = s.cuenta != null && (r == org.arviko.connect.nauta.ResultadoCierre.SIN_RED || r == org.arviko.connect.nauta.ResultadoCierre.SIN_WIFI)
    val portal = r != org.arviko.connect.nauta.ResultadoCierre.SIN_WIFI
    AlertDialog(onDismissRequest = { s.cierre = null },
        title = { Text(if (r == org.arviko.connect.nauta.ResultadoCierre.YA_CERRADA) "Sesión ya cerrada" else "No se cerró la sesión") },
        text = {
            Column {
                Text(org.arviko.connect.nauta.NautaDirecto.mensaje(r))
                if (portal) Text(org.arviko.connect.nauta.NautaDirecto.AVISO_PORTAL, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            if (reintentar) BotonPrincipal(onClick = { s.cerrar(alcance) }) { Text("Volver a intentar") }
            else TextButton(onClick = { s.cierre = null }, modifier = Modifier.pulsable()) { Text("Entendido") }
        },
        dismissButton = {
            if (portal) TextButton(onClick = { s.cierre = null; abrirWeb(contexto, url("portal_wifi", "https://secure.etecsa.net:8443")) }, modifier = Modifier.pulsable()) { Text("Abrir el portal") }
            else if (reintentar) TextButton(onClick = { s.cierre = null; org.arviko.connect.nauta.NautaDirecto.olvidar(contexto); s.refrescar() }, modifier = Modifier.pulsable()) {
                Text("Olvidar esta sesión")
            }
        })
}

/** Estado de la sesión abierta con «Conectar» (se recuerda aunque se cierre la app). */
class SesionDirecta(private val c: Context) {
    val contexto: Context get() = c
    var cuenta by mutableStateOf(org.arviko.connect.nauta.SesionNauta.alias(c))
    var id by mutableStateOf(org.arviko.connect.nauta.SesionNauta.cuenta(c))
    var restante by mutableStateOf(org.arviko.connect.nauta.SesionNauta.restante(c))
    var inicio by mutableStateOf(org.arviko.connect.datos.ContadorSesion.inicio(c))
    var trabajando by mutableStateOf(false)
    var mensaje by mutableStateOf<String?>(null)
    var cierre by mutableStateOf<org.arviko.connect.nauta.ResultadoCierre?>(null)
    fun cerrar(alcance: kotlinx.coroutines.CoroutineScope) {
        if (trabajando) return
        trabajando = true; cierre = null; mensaje = null
        alcance.launch {
            val r = runCatching { org.arviko.connect.nauta.NautaDirecto.cerrar(c) }.getOrDefault(org.arviko.connect.nauta.ResultadoCierre.SIN_RED)
            trabajando = false; refrescar()
            if (r == org.arviko.connect.nauta.ResultadoCierre.CERRADA) android.widget.Toast.makeText(c, org.arviko.connect.nauta.NautaDirecto.mensaje(r), android.widget.Toast.LENGTH_SHORT).show()
            else cierre = r
        }
    }
    fun refrescar() {
        cuenta = org.arviko.connect.nauta.SesionNauta.alias(c); id = org.arviko.connect.nauta.SesionNauta.cuenta(c)
        restante = org.arviko.connect.nauta.SesionNauta.restante(c); inicio = org.arviko.connect.datos.ContadorSesion.inicio(c)
    }
}

@Composable
internal fun rememberSesionDirecta(): SesionDirecta {
    val c = LocalContext.current
    val s = remember { SesionDirecta(c) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { s.refrescar(); onPauseOrDispose { } }
    return s
}

@Composable
private fun EstadoSesionDirecta(s: SesionDirecta, usuario: String?, red: TipoCuenta?, ventanita: ControlVentanita, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    // Un solo reloj por segundo; lo leen el texto del contador y el dibujo del aro, no toda la pantalla.
    val ahora = remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { ahora.longValue = System.currentTimeMillis(); delay(1000 - ahora.longValue % 1000) } }
    // El portal puede decir cuánto queda: se pregunta al entrar y cada 5 minutos (si no lo dice, no se inventa).
    LaunchedEffect(s.inicio) {
        while (s.inicio != null) {
            runCatching { org.arviko.connect.nauta.NautaDirecto.refrescarRestante(contexto) }
            s.refrescar(); delay(5 * 60_000L)
        }
    }
    val fin = s.restante?.let { (seg, en) -> en + seg * 1000 }
    val total = s.restante?.first?.times(1000)
    var confirmarCierre by remember { mutableStateOf(false) }
    var verAviso by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf(org.arviko.connect.nauta.AvisoNauta.actual(contexto)) }

    fun cerrar() { s.cerrar(alcance); aviso = org.arviko.connect.nauta.AvisoNauta.actual(contexto) }

    val hora = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    fun enReloj(ms: Long) = hora.format(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()))
    val c = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
        // Los colores de ARVIKO (marino → azul), igual en claro y oscuro: texto blanco, contraste AA.
        Row(Modifier.fillMaxWidth().clip(FORMA_LISTA).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(MARINO, AZUL_HONDO)))
            .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                AroNauta(ahora, fin, total, quieta)
                MascotaFlotando(quieta)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                PastillaConectado(quieta)
                Text(if (fin != null) "Tiempo restante" else "Tiempo de sesión", style = MaterialTheme.typography.labelMedium, color = BLANCO_SUAVE,
                    modifier = Modifier.padding(top = 6.dp))
                if (fin != null) Cuenta(ahora, hasta = fin, grande = true) else s.inicio?.let { Cuenta(ahora, desde = it, grande = true) }
                Text(s.cuenta.orEmpty().ifBlank { "Tu cuenta" }, color = BLANCO, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                usuario?.let { Text(it, color = BLANCO_SUAVE, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            }
        }
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val celda = Modifier.weight(1f).fillMaxHeight()
            DatoChico("Desde", celda) { CifraChica(s.inicio?.let(::enReloj) ?: "—") }
            DatoChico("Red", celda) { CifraChica(nombreTipo(red ?: TipoCuenta.WIFI)) }
            if (fin != null) DatoChico("Conectado", celda) { s.inicio?.let { Cuenta(ahora, desde = it, grande = false) } }
            else DatoChico("Queda", celda) { CifraChica("Sin dato", Modifier.semantics { contentDescription = "Tiempo restante no disponible" }) }
            Velocidad(celda)
        }
        s.mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        BotonConEspera(if (s.trabajando) EstadoEspera.ESPERANDO else EstadoEspera.REPOSO, onClick = { confirmarCierre = true },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = c.errorContainer, contentColor = c.onErrorContainer),
            modifier = Modifier.fillMaxWidth(), descripcionEspera = "Cerrando la sesión", cristalColor = ROJO_CIERRE) {
            Text("Cerrar sesión", style = MaterialTheme.typography.titleSmall)
        }
        ListaPlana {
            FilaPlana("Aviso de tiempo", detalle = aviso?.let { (cuando, cierra) -> (if (cierra) "Se cierra sola a las " else "Aviso a las ") + enReloj(cuando) }
                ?: "Te aviso para no gastar de más", icono = Iconos.Reloj, alTocar = { verAviso = true }) { FlechaFila() }
            FilaInterruptor("Ventanita de velocidad", "Encima de las otras apps", ventanita.activa, icono = Iconos.Senal, alCambiar = ventanita::poner)
        }
    }

    if (confirmarCierre) AlertDialog(onDismissRequest = { confirmarCierre = false },
        title = { Text("¿Cerrar la sesión Nauta?") },
        text = { Text("Se desconecta internet de esta Wi-Fi y deja de contar tu tiempo.") },
        confirmButton = { BotonPrincipal(onClick = { confirmarCierre = false; cerrar() },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Cerrar sesión") } },
        dismissButton = { TextButton(onClick = { confirmarCierre = false }, modifier = Modifier.pulsable()) { Text("Seguir conectado") } })

    var pedirExacta by remember { mutableStateOf(false) }
    fun trasProgramar(cierra: Boolean) { if (cierra && !org.arviko.connect.nauta.AvisoNauta.puedeSerExacta(contexto)) pedirExacta = true }
    if (pedirExacta) DialogoAlarmaExacta { pedirExacta = false }
    if (verAviso) HojaAvisoTiempo(aviso, alCerrar = { verAviso = false }, alGuardar = { min, cierra ->
        org.arviko.connect.nauta.AvisoNauta.programar(contexto, min, cierra); aviso = org.arviko.connect.nauta.AvisoNauta.actual(contexto); verAviso = false
        trasProgramar(cierra)
    }, alQuitar = { org.arviko.connect.nauta.AvisoNauta.cancelar(contexto); aviso = null; verAviso = false },
        alGuardarHora = { h, m, cierra ->
            org.arviko.connect.nauta.AvisoNauta.programarALa(contexto, h, m, cierra); aviso = org.arviko.connect.nauta.AvisoNauta.actual(contexto); verAviso = false
            trasProgramar(cierra)
        })
}

private val MARINO = androidx.compose.ui.graphics.Color(0xFF020F4F)
private val AZUL_HONDO = androidx.compose.ui.graphics.Color(0xFF0A3FA8)
private val CIAN = androidx.compose.ui.graphics.Color(0xFF1BFBFD)
private val TURQUESA = androidx.compose.ui.graphics.Color(0xFF5EF0E6)
private val BLANCO = androidx.compose.ui.graphics.Color.White
internal val ROJO_CIERRE = androidx.compose.ui.graphics.Color(0xFFC62828)
private val BLANCO_SUAVE = androidx.compose.ui.graphics.Color(0xFFD5E2FF)

/** Contador: solo este texto se recompone cada segundo. [hasta]: cuenta atrás; [desde]: lo que llevas. */
@Composable
private fun Cuenta(ahora: androidx.compose.runtime.State<Long>, desde: Long? = null, hasta: Long? = null, grande: Boolean, prefijo: String = "") {
    val seg = (if (hasta != null) (hasta - ahora.value) / 1000 else (ahora.value - (desde ?: ahora.value)) / 1000).coerceAtLeast(0)
    val t = tiempoAro(seg)
    val estilo = (if (grande) MaterialTheme.typography.displayMedium else MaterialTheme.typography.titleMedium).copy(fontFeatureSettings = CIFRAS)
    Column(modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = (if (hasta != null) "Quedan " else if (grande) "Tiempo de sesión " else "Conectado ") +
            "${seg / 3600} horas ${(seg / 60) % 60} minutos"
    }) {
        Text(prefijo + t.principal + if (grande) t.segundos?.let { " $it" }.orEmpty() else "", color = if (grande) BLANCO else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold, style = estilo, maxLines = 1, softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = estilo.fontSize, stepSize = 1.sp))
    }
}

/** Aro grande: con tiempo restante, lo que queda en degradado ARVIKO; sin él, un arco que gira suave. */
@Composable
private fun AroNauta(ahora: androidx.compose.runtime.State<Long>, fin: Long?, total: Long?, quieta: Boolean) {
    val giro = if (quieta || fin != null) null else androidx.compose.animation.core.rememberInfiniteTransition(label = "giro")
        .animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(6000,
            easing = androidx.compose.animation.core.LinearEasing)), label = "g")
    val degradado = remember { androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Marca.AzulClaro, CIAN, TURQUESA, Marca.AzulClaro)) }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = giro?.value ?: 0f }) {
        val grosor = 7.dp.toPx()
        val radio = size.minDimension / 2 - grosor
        val arco = androidx.compose.ui.graphics.drawscope.Stroke(grosor, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(BLANCO.copy(alpha = 0.06f), radius = radio - grosor)
        drawCircle(BLANCO.copy(alpha = 0.12f), radius = radio, style = androidx.compose.ui.graphics.drawscope.Stroke(grosor))
        val barrido = if (fin != null && total != null && total > 0) 360f * ((fin - ahora.value).toFloat() / total).coerceIn(0f, 1f) else 100f
        val tl = androidx.compose.ui.geometry.Offset(center.x - radio, center.y - radio)
        val tam = androidx.compose.ui.geometry.Size(radio * 2, radio * 2)
        // Halo suave debajo del arco (barato: un trazo más ancho y transparente).
        drawArc(CIAN.copy(alpha = 0.18f), -90f, barrido, false, tl, tam, style = androidx.compose.ui.graphics.drawscope.Stroke(grosor * 2.2f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawArc(degradado, -90f, barrido, false, tl, tam, style = arco)
    }
}

@Composable
private fun PastillaConectado(quieta: Boolean) {
    val alfa = if (quieta) null else androidx.compose.animation.core.rememberInfiniteTransition(label = "punto").animateFloat(0.35f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    androidx.compose.material3.Surface(color = CIAN.copy(alpha = 0.14f), shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, CIAN.copy(alpha = 0.4f))) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).graphicsLayer { alpha = alfa?.value ?: 1f }.background(CIAN, androidx.compose.foundation.shape.CircleShape))
            Text("Conectado", color = CIAN, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** La mascota sube y baja despacio (solo en la capa gráfica: no recompone nada). */
@Composable
private fun MascotaFlotando(quieta: Boolean) {
    val y = if (quieta) null else androidx.compose.animation.core.rememberInfiniteTransition(label = "flota").animateFloat(-3f, 3f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1800), androidx.compose.animation.core.RepeatMode.Reverse), label = "y")
    Box(Modifier.graphicsLayer { translationY = (y?.value ?: 0f) * density }) { Mascota(EstadoMascota.CONECTADO, tamano = 54.dp) }
}

/** Velocidad de bajada aproximada (todo el teléfono), cada 2 s; si Android no la da, no sale. */
@Composable
private fun Velocidad(modifier: Modifier) {
    var bps by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        var antes = android.net.TrafficStats.getTotalRxBytes()
        if (antes < 0) return@LaunchedEffect
        while (true) {
            delay(2000)
            val ya = android.net.TrafficStats.getTotalRxBytes()
            bps = ((ya - antes) / 2).coerceAtLeast(0); antes = ya
        }
    }
    bps?.let { b -> DatoChico("Bajada", modifier) { CifraChica(when {
        b >= 1_048_576 -> "%.1f MB/s".format(b / 1_048_576.0)
        b >= 1024 -> "${b / 1024} KB/s"
        else -> "$b B/s"
    }) } }
}

@Composable
internal fun DialogoAlarmaExacta(alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    AlertDialog(onDismissRequest = alCerrar,
        title = { Text("Para cerrar a la hora justa") },
        text = { Text("El cierre ya está programado, pero sin el permiso «Alarmas y recordatorios» Android puede retrasarlo hasta una hora y gastarías tiempo de tu cuenta. ARVIKO solo lo usa para esto.") },
        confirmButton = { BotonPrincipal(onClick = {
            alCerrar()
            if (android.os.Build.VERSION.SDK_INT >= 31) org.arviko.connect.telefonia.abrirSeguro(contexto,
                android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + contexto.packageName)),
                "Búscalo en los ajustes de Android: Alarmas y recordatorios.")
        }) { Text("Dar permiso") } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.pulsable()) { Text("Ahora no") } })
}

/** Hoja «Aviso de tiempo»: avisar en 15/30/60 min, en los que digas o a una hora del reloj; opción de cerrar la sesión sola. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HojaAvisoTiempo(actual: Pair<Long, Boolean>?, alCerrar: () -> Unit, alGuardar: (Int, Boolean) -> Unit, alQuitar: () -> Unit,
    alGuardarHora: (Int, Int, Boolean) -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = alCerrar) { ContenidoAvisoTiempo(actual, alGuardar, alQuitar, alGuardarHora) }
}

@Composable
internal fun ContenidoAvisoTiempo(actual: Pair<Long, Boolean>?, alGuardar: (Int, Boolean) -> Unit, alQuitar: () -> Unit,
    alGuardarHora: (Int, Int, Boolean) -> Unit = { _, _, _ -> }) {
    var minutos by remember { mutableStateOf(30) }
    var propio by remember { mutableStateOf("") }
    var cierra by remember { mutableStateOf(actual?.second ?: false) }
    var aUnaHora by remember { mutableStateOf(false) }
    val reloj = androidx.compose.material3.rememberTimePickerState(
        initialHour = java.time.LocalTime.now().plusHours(1).hour, initialMinute = 0, is24Hour = true)
    run {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Iconos.Reloj, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("Aviso de tiempo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Te aviso para que no se te vaya el tiempo.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("En unos minutos", "A una hora").forEachIndexed { i, nombre ->
                    SegmentedButton(selected = aUnaHora == (i == 1), onClick = { aUnaHora = i == 1 },
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, 2), modifier = Modifier.pulsable()) { Text(nombre) }
                }
            }
            if (aUnaHora) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.TimeInput(reloj)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { m ->
                        androidx.compose.material3.FilterChip(selected = propio.isBlank() && minutos == m, onClick = { minutos = m; propio = "" },
                            label = { Text("$m min") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).pulsable())
                    }
                }
                androidx.compose.material3.OutlinedTextField(propio, { propio = it.filter(Char::isDigit).take(3) }, singleLine = true,
                    label = { Text("Otro (minutos)") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (aUnaHora) "Cerrar sesión sola a esa hora" else "Cerrar sesión sola al llegar", style = MaterialTheme.typography.bodyLarge)
                    Text("Además del aviso, ARVIKO cierra la sesión.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                InterruptorAzul(cierra) { cierra = it }
            }
            val elegidos = propio.toIntOrNull()?.takeIf { it in 1..720 } ?: minutos
            BotonPrincipal(onClick = { if (aUnaHora) alGuardarHora(reloj.hour, reloj.minute, cierra) else alGuardar(elegidos, cierra) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (aUnaHora) "%s a las %02d:%02d".format(if (cierra) "Cerrar" else "Avisarme", reloj.hour, reloj.minute)
                    else "Avisarme en $elegidos min", style = MaterialTheme.typography.titleSmall)
            }
            if (actual != null) TextButton(onClick = alQuitar, modifier = Modifier.fillMaxWidth().pulsable()) { Text("Quitar el aviso") }
        }
    }
}

/** «Conectar»: intenta entrar directo; si el certificado no valida, explica y abre la ventana oficial con autocompletado. */
@Composable
private fun DialogoAutenticar(cuenta: CuentaNauta, s: SesionDirecta, alCerrar: () -> Unit, abrirOficial: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var estado by remember { mutableStateOf<org.arviko.connect.nauta.ResultadoLogin?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    val activo = autocompletadoActivo(contexto)
    // Se pulsó «Conectar»: empieza ya, sin otro botón.
    LaunchedEffect(cuenta.id) {
        trabajando = true
        estado = org.arviko.connect.nauta.NautaDirecto.autenticar(contexto, cuenta)
        trabajando = false; s.refrescar(); s.mensaje = null
    }
    val r = estado
    AlertDialog(onDismissRequest = { if (!trabajando) alCerrar() },
        icon = { Mascota(when { trabajando -> EstadoMascota.CONECTANDO; r == null -> EstadoMascota.CONECTANDO; r is org.arviko.connect.nauta.ResultadoLogin.Conectado -> EstadoMascota.CONECTADO; else -> EstadoMascota.ERROR }, tamano = 56.dp) },
        title = { Text(when (r) {
            null -> "Conectando"
            is org.arviko.connect.nauta.ResultadoLogin.Conectado -> "¡Conectado!"
            is org.arviko.connect.nauta.ResultadoLogin.SinCertificado -> "Usa la ventana oficial"
            else -> "No se pudo entrar"
        }) },
        text = { Column {
            when (r) {
                null -> Text("Entrando con ${cuenta.alias.ifBlank { cuenta.usuario }}…")
                is org.arviko.connect.nauta.ResultadoLogin.Conectado -> Text("Ya tienes internet con ${cuenta.alias}. Cuando termines, toca «Cerrar sesión».")
                is org.arviko.connect.nauta.ResultadoLogin.SinCertificado -> Text("ETECSA usa un certificado que Android no reconoce; por tu seguridad, ARVIKO no envía tu contraseña directamente. " +
                    if (activo) "Te la rellenamos en la ventana oficial: toca el usuario y elige «ARVIKO · ${cuenta.alias}»."
                    else "Activa el autocompletado de ARVIKO y te la rellenamos en la ventana oficial.")
                is org.arviko.connect.nauta.ResultadoLogin.Rechazado -> Column {
                    Text("ETECSA respondió: «${r.mensaje}»")
                    // Sin los datos de esa otra sesión, ARVIKO no puede cerrarla: el portal tampoco deja.
                    if (Regex("conectad", RegexOption.IGNORE_CASE).containsMatchIn(r.mensaje)) Text(
                        "Esa cuenta ya tiene una sesión abierta fuera de ARVIKO. Para cerrarla, apaga el Wi-Fi y espera 1–2 min; luego vuelve a entrar desde aquí.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                is org.arviko.connect.nauta.ResultadoLogin.SinPortal -> Text(r.motivo)
            }
        } },
        confirmButton = {
            when (r) {
                null -> BotonConEspera(if (trabajando) EstadoEspera.ESPERANDO else EstadoEspera.REPOSO, onClick = {
                    trabajando = true
                    alcance.launch {
                        estado = org.arviko.connect.nauta.NautaDirecto.autenticar(contexto, cuenta)
                        trabajando = false; s.refrescar(); s.mensaje = null
                    }
                }, modifier = Modifier.width(160.dp), descripcionEspera = "Entrando") { Text("Conectar") }
                is org.arviko.connect.nauta.ResultadoLogin.Conectado -> {
                    val vista = androidx.compose.ui.platform.LocalView.current
                    LaunchedEffect(Unit) { vibrar(vista, true) }
                    BotonPrincipal(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) {
                        PalomitaDibujada(Modifier.padding(end = 6.dp), tamano = 20.dp, descripcion = null); Text("Listo")
                    }
                }
                else -> BotonPrincipal(onClick = abrirOficial, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir ventana oficial") }
            }
        },
        dismissButton = {
            if (r is org.arviko.connect.nauta.ResultadoLogin.SinCertificado && !activo)
                TextButton(onClick = { pedirAutocompletado(contexto) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Activar autocompletado") }
            else if (r !is org.arviko.connect.nauta.ResultadoLogin.Conectado)
                TextButton(onClick = alCerrar, enabled = !trabajando, modifier = Modifier.heightIn(min = 48.dp).pulsable(!trabajando)) { Text("Cancelar") }
        })
}

/** «usuario@nauta.com.cu» → «us•••io@nauta.com.cu»: se reconoce sin enseñarlo entero. */
internal fun usuarioOculto(usuario: String): String {
    val arroba = usuario.indexOf('@').let { if (it < 0) usuario.length else it }
    val nombre = usuario.substring(0, arroba)
    val resto = usuario.substring(arroba)
    if (nombre.length <= 3) return nombre.take(1) + "•••" + resto
    return nombre.take(2) + "•••" + nombre.takeLast(2) + resto
}
