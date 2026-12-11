package org.arviko.connect.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.designsystem.ModoTema

/** Ajustes (pestaña «Más»): secciones plegables con buscador, como en ARVIKO Shop. */
@Composable
fun PantallaAjustes(apariencia: AjustesApariencia, alCambiarApariencia: (AjustesApariencia) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado

    val contexto = androidx.compose.ui.platform.LocalContext.current
    var filtro by rememberSaveable { mutableStateOf("") }
    var abierta by rememberSaveable { mutableStateOf<String?>(null) }
    val bloqueo = remember { org.arviko.connect.datos.Bloqueo.de(contexto) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado("Ajustes")
        androidx.compose.material3.OutlinedTextField(filtro, { filtro = it.take(30) }, singleLine = true,
            placeholder = { Text("Buscar un ajuste (PIN, tema, copia…)") },
            leadingIcon = { Icon(Iconos.Info, null) }, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth())

        SeccionAjustes("Tu línea", Iconos.Movil, "sim historial compras recargas red señal 4g mensajes sms etecsa", filtro, abierta, { abierta = it }) {
            LocalTelefonia.current?.let { t ->
                Bloque("SIM", Iconos.Movil) {
                    Text("Con cuál consulta ARVIKO.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = e.s))
                    ElegirSim(t)
                }
            }
            TuRed()
        }

        // Historial: su propia sección desplegable, cerrada al abrir Más (Roz, 9 dic 2026).
        SeccionAjustes("Historial", Iconos.Reloj, "historial compras pedidos recargas gasto consejo consultas", filtro, abierta, { abierta = it }) {
            Historial()
        }
        SeccionAjustes("Apariencia", Iconos.Ajustes, "tema oscuro claro negro puro bateria letra tamaño grande animaciones lento", filtro, abierta, { abierta = it }) {
        Bloque("Tema y letra", Iconos.Ajustes) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = e.s)) {
                ModoTema.entries.forEachIndexed { i, modo ->
                    SegmentedButton(selected = apariencia.modo == modo, onClick = { alCambiarApariencia(apariencia.copy(modo = modo)) },
                        shape = SegmentedButtonDefaults.itemShape(i, ModoTema.entries.size)) { Text(modo.titulo) }
                }
            }
            Text("Tamaño de letra", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = e.s, bottom = e.s))
            val tamanos = org.arviko.connect.core.designsystem.TamanoLetra.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                tamanos.forEachIndexed { i, t ->
                    SegmentedButton(selected = apariencia.tamanoLetra == t, onClick = { alCambiarApariencia(apariencia.copy(tamanoLetra = t)) },
                        shape = SegmentedButtonDefaults.itemShape(i, tamanos.size)) { Text(t.titulo, maxLines = 1) }
                }
            }
            Interruptor("Negro puro", "En el tema oscuro, fondo totalmente negro: gasta menos batería en muchas pantallas.", apariencia.negroPuro) {
                alCambiarApariencia(apariencia.copy(negroPuro = it))
            }
            Interruptor("Reducir animaciones", "Si la app te va lenta: ARVIKO y las pantallas se quedan quietos y todo va más fluido.",
                apariencia.reducirAnimaciones) {
                alCambiarApariencia(apariencia.copy(reducirAnimaciones = it))
            }
            InterruptoresPreferencias(listOf(Triple("Modo sencillo", "Inicio con 4 botones grandes: saldo, recargar, *99 y llamar. Pensado para mayores.",
                org.arviko.connect.datos.Preferencias::modoSencillo to org.arviko.connect.datos.Preferencias::ponerModoSencillo)))
            InterruptoresPreferencias(listOf(Triple("Vibrar al terminar", "Un toque corto cuando una consulta o una compra sale bien o falla.",
                org.arviko.connect.datos.Preferencias::vibrar to org.arviko.connect.datos.Preferencias::ponerVibrar)))
        }
        }

        SeccionAjustes("Seguridad y privacidad", Iconos.Candado, "pin huella bloqueo seguridad privacidad capturas contraseña datos conexion", filtro, abierta, { abierta = it }) {
            BloqueSeguridad(bloqueo)
            InterruptoresPreferencias(listOf(Triple("Ocultar cantidades", "Tu saldo sale como •••• CUP en Inicio y en el widget. También se cambia con el ojo de Inicio.",
                org.arviko.connect.datos.Preferencias::ocultarMontos to org.arviko.connect.datos.Preferencias::ponerOcultarMontos)))
            LimiteVerificar()
            org.arviko.connect.acerca.BloquePrivacidad()
        }

        SeccionAjustes("Alertas y permisos", Iconos.Reloj, "alerta aviso recarga saldo paquetes vencen permisos notificaciones telefono", filtro, abierta, { abierta = it }) {
            Bloque("Alertas", Iconos.Info) {
                InterruptorDiaRecarga()
                AlertasDeSaldo()
                InterruptoresPreferencias(listOf(Triple("Contador de Nauta en la barra",
                    "Con Nauta abierta, el tiempo sale arriba en la barra de estado (Android 16 o más nuevo).",
                    org.arviko.connect.datos.Preferencias::contadorEnBarra to org.arviko.connect.datos.Preferencias::ponerContadorEnBarra)))
            }
            Bloque("Permisos", Iconos.Candado) { EstadoPermisos() }
        }

        SeccionAjustes("Tus datos", Iconos.Datos, "copia guardar recuperar restaurar borrar todo", filtro, abierta, { abierta = it }) {
            TusDatos()
        }

        SeccionAjustes("Ayuda", Iconos.Info, "ayuda preguntas dudas faq error temporal opcion no valida pin cobra sim nauta borrar",
            filtro, abierta, { abierta = it }) {
            Bloque("Preguntas frecuentes", Iconos.Info) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = e.xs)) {
                    Mascota(EstadoMascota.GUINO, tamano = 48.dp)
                    Text("Tranquilo, aquí te explico lo más común.", style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = e.s))
                }
                AyudaSinInternet()
            }
        }
        SeccionAjustes("Logros", Iconos.Estrella, "logros medallas premios semana recarga compra nauta", filtro, abierta, { abierta = it }) {
            Bloque("Tus logros", Iconos.Estrella) { ListaLogros() }
        }
        SeccionAjustes("Información y códigos", Iconos.Asterisco, "informacion util webs oficiales codigos avanzado ussd registro tecnico fallo depuracion", filtro, abierta, { abierta = it }) {
            InformacionUtil()
            EnlacesOficiales()
            Bloque("Avanzado", Iconos.Asterisco) { CodigosDeCompra() }
            Bloque("Registro técnico", Iconos.Info) { RegistroTecnicoVista() }
        }

        SeccionAjustes("Acerca de", Iconos.Info, "version actualizacion licencias fallo sugerir correo mascota", filtro, abierta, { abierta = it }) {
            var verLicencias by remember { mutableStateOf(false) }
            if (verLicencias) org.arviko.connect.acerca.PantallaLicencias { verLicencias = false }
            Bloque("Acerca de", Iconos.Info) {
                Fila("Versión", org.arviko.connect.BuildConfig.VERSION_NAME)
                Fila("Licencia", "GPL-3.0 (código abierto)")
                TextButton(onClick = { verLicencias = true }) { Text("Ver licencias") }
            Text("Mascota", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = e.s))
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = e.xs), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(e.xs)) {
                EstadoMascota.entries.forEach { estado ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Mascota(estado, tamano = 56.dp)
                        Text(estado.nombreCorto(), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
            }
        }
            Bloque("Versiones nuevas", Iconos.Importar) { org.arviko.connect.acerca.AjustesAvisoVersion() }
            org.arviko.connect.acerca.BloqueReportar()
        }

        // Siempre a la vista, como en Shop.
        org.arviko.connect.acerca.BloqueActualizacion()
        org.arviko.connect.acerca.BloqueSiguenos()
        Surface(color = ConnectTheme.estado.avisoFondo, contentColor = ConnectTheme.estado.aviso, shape = RoundedCornerShape(14.dp)) {
            Text("ARVIKO no es una app oficial de ETECSA. Solo te ayuda a usar los códigos y canales oficiales.",
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(12.dp))
        }
    }
}

/** Sección plegable de Ajustes. Con búsqueda, solo salen las que coinciden, ya abiertas. */
@Composable
private fun SeccionAjustes(titulo: String, icono: androidx.compose.ui.graphics.vector.ImageVector, palabras: String, filtro: String,
    abierta: String?, abrir: (String?) -> Unit, contenido: @Composable () -> Unit) {
    val buscando = filtro.isNotBlank()
    if (buscando && !coincideAjuste(filtro, titulo, palabras)) return
    val abiertaAhora = buscando || abierta == titulo
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .androidx_clic(enabled = !buscando, etiqueta = if (abiertaAhora) "Cerrar" else "Abrir") { abrir(if (abiertaAhora) null else titulo) }
            .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                Icon(icono, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(10.dp))
            }
            Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp)
                .androidx_encabezado())
            val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
            val giro by androidx.compose.animation.core.animateFloatAsState(if (abiertaAhora) 270f else 90f,
                androidx.compose.animation.core.tween(if (quieta) 0 else 220), label = "flecha")
            if (!buscando) Icon(Iconos.Flecha, null, modifier = Modifier.graphicsLayer { rotationZ = giro })
        }
    }
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    androidx.compose.animation.AnimatedVisibility(abiertaAhora,
        enter = if (quieta) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = if (quieta) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()) {
        Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.m)) { contenido() }
    }
}

/** La búsqueda ignora mayúsculas y tildes. */
fun coincideAjuste(filtro: String, titulo: String, palabras: String): Boolean {
    fun n(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
    val f = n(filtro.trim())
    return f.isEmpty() || f in n(titulo) || n(palabras).split(' ').any { it.startsWith(f) || f in it }
}

private fun Modifier.androidx_clic(enabled: Boolean, etiqueta: String, alTocar: () -> Unit) =
    this.clickable(enabled = enabled, onClickLabel = etiqueta, role = Role.Button, onClick = alTocar)

private fun Modifier.androidx_encabezado() = this.semantics { heading() }

/** Bloqueo con PIN y huella. */
@Composable
private fun BloqueSeguridad(bloqueo: org.arviko.connect.datos.Bloqueo) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var conPin by remember { mutableStateOf(bloqueo.activo) }
    var conHuella by remember { mutableStateOf(bloqueo.conHuella) }
    var dialogo by remember { mutableStateOf<String?>(null) }
    var olvido by remember { mutableStateOf(false) }
    val actividad = contexto as? org.arviko.connect.MainActivity
    Bloque("Seguridad", Iconos.Candado) {
        Interruptor("Bloquear con PIN", "Al abrir ARVIKO y al volver tras 1 minuto fuera. También se pide para cambiar tus cuentas Nauta.", conPin) {
            dialogo = if (it) "poner" else "quitar"
        }
        if (conPin && (actividad?.huellaFuerte() == true)) Interruptor("Desbloquear también con la huella", "Solo con huella segura del teléfono.", conHuella) {
            conHuella = it; bloqueo.conHuella = it
        }
        if (conPin) TextButton(onClick = { olvido = true }) { Text("¿Olvidaste el PIN?") }
    }
    dialogo?.let { d ->
        DialogoPin(quitar = d == "quitar", bloqueo = bloqueo) {
            dialogo = null; conPin = bloqueo.activo; conHuella = bloqueo.conHuella; actividad?.protegerPantalla()
        }
    }
    if (olvido) AvisoOlvidoPin { olvido = false }
}

private fun EstadoMascota.nombreCorto() = when (this) {
    EstadoMascota.CARGANDO -> "Cargando"
    EstadoMascota.EXITO -> "Éxito"
    EstadoMascota.ERROR -> "Error"
    EstadoMascota.VACIO -> "Vacío"
    EstadoMascota.TRISTE -> "Triste"
    EstadoMascota.ALEGRE -> "Alegre"
    EstadoMascota.SORPRENDIDO -> "Sorpresa"
    EstadoMascota.DORMIDO -> "Dormido"
    EstadoMascota.CONECTANDO -> "Conectando"
    EstadoMascota.CONECTADO -> "Conectado"
    EstadoMascota.CELEBRA -> "Fiesta"
    EstadoMascota.GUINO -> "Guiño"
}

@Composable
private fun Fila(titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(valor, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Iconos.Flecha, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LimiteVerificar() {
    val contexto = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = org.arviko.connect.datos.Preferencias.version
    val seguro = remember { contexto.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure == true }
    val actual = org.arviko.connect.datos.Preferencias.limiteVerificar(contexto)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("Pedir huella para montos grandes", style = MaterialTheme.typography.bodyLarge)
        Text(if (seguro) "Antes de comprar o transferir desde ese monto, ARVIKO pide tu huella o el bloqueo del teléfono."
            else "Pon un bloqueo de pantalla en el teléfono (PIN, patrón o huella) para usar esto.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            org.arviko.connect.datos.Preferencias.LIMITES_VERIFICAR.forEach { cup ->
                androidx.compose.material3.FilterChip(selected = actual == cup, enabled = seguro || cup == 0L,
                    onClick = { org.arviko.connect.datos.Preferencias.ponerLimiteVerificar(contexto, cup) },
                    label = { Text(if (cup == 0L) "Nunca" else "Desde $cup CUP") }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
    }
}

@Composable
private fun InterruptoresPreferencias(lista: List<Triple<String, String, Pair<(android.content.Context) -> Boolean, (android.content.Context, Boolean) -> Unit>>>) {
    val contexto = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = org.arviko.connect.datos.Preferencias.version
    lista.forEach { (titulo, detalle, leerYPoner) ->
        Interruptor(titulo, detalle, leerYPoner.first(contexto)) { leerYPoner.second(contexto, it) }
    }
}

@Composable
private fun Interruptor(titulo: String, detalle: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    // Toda la fila se puede tocar, y TalkBack la lee como un solo interruptor.
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(activo, role = Role.Switch, onValueChange = alCambiar),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = activo, onCheckedChange = null)
    }
}

/**
 * Ajustes → Avanzado → «Comprobar códigos de compra»: estado del código directo de cada plan.
 * Hasta comprobarlo en un móvil, «Contratar» abre el menú *133# (decisión de Roz, 9 dic 2026).
 */
@Composable
private fun CodigosDeCompra() {
    val c = MaterialTheme.colorScheme
    val catalogo = remember { org.arviko.connect.core.catalog.CargadorCatalogo.incluido() }
    var abierto by rememberSaveable { mutableStateOf(false) }
    val todo = remember {
        catalogo.planes.filter { org.arviko.connect.core.catalog.Canal.USSD_133 in it.canales }.map { it.nombre to it.codigoDirecto } +
            catalogo.servicios.map { it.nombre to it.codigoDirecto }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(abierto, role = Role.Button) { abierto = it },
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Comprobar códigos de compra", style = MaterialTheme.typography.bodyLarge)
            val listos = todo.count { it.second?.verificadoCampo == true }
            Text("$listos de ${todo.size} comprobados. Los demás se contratan desde el menú *133#.",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        Icon(Iconos.Flecha, contentDescription = null, tint = c.onSurfaceVariant,
            modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (abierto) 90f else 0f })
    }
    if (abierto) Column {
        todo.forEach { (nombre, directo) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (directo?.verificadoCampo == true) Etiqueta("Comprobado", ConnectTheme.estado.bienFondo, ConnectTheme.estado.bien)
                else Etiqueta("Por menú *133#", c.surfaceContainerHighest, c.onSurfaceVariant)
            }
        }
    }
}

/** Aviso del día de recarga: de verdad (se guarda y programa la alarma). Pide notificaciones al encenderlo. */
@Composable
private fun InterruptorDiaRecarga() {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var activo by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.AvisoRecarga.activo(contexto)) }
    val permiso = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { concedido ->
        activo = concedido
        org.arviko.connect.datos.AvisoRecarga.activar(contexto, concedido)
    }
    Interruptor("Día de recarga", "Te aviso por la mañana del día en que ya puedes volver a recargar.", activo) { si ->
        if (si && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(contexto,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permiso.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            activo = si
            org.arviko.connect.datos.AvisoRecarga.activar(contexto, si)
        }
    }
}

/** Saldo bajo (con umbral) y paquetes por vencer: de verdad, tras las consultas que hagas tú. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AlertasDeSaldo() {
    val c = androidx.compose.ui.platform.LocalContext.current
    var saldo by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.saldoBajoActivo(c)) }
    var umbral by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.umbralCup(c)) }
    var paquetes by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.paquetesActivo(c)) }
    var pendiente by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    val aplicar = { cual: String, si: Boolean ->
        if (cual == "saldo") { saldo = si; org.arviko.connect.datos.Alertas.activarSaldoBajo(c, si) }
        else { paquetes = si; org.arviko.connect.datos.Alertas.activarPaquetes(c, si) }
    }
    val permiso = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> pendiente?.let { aplicar(it, ok) }; pendiente = null }
    val pedirOActivar = { cual: String, si: Boolean ->
        if (si && android.os.Build.VERSION.SDK_INT >= 33 && !concedido(c, android.Manifest.permission.POST_NOTIFICATIONS)) {
            pendiente = cual; permiso.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else aplicar(cual, si)
    }
    Interruptor("Saldo bajo", "Al consultar, si tu saldo baja de $umbral CUP te aviso.", saldo) { pedirOActivar("saldo", it) }
    if (saldo) Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        org.arviko.connect.datos.Alertas.UMBRALES.forEach { u ->
            androidx.compose.material3.FilterChip(selected = umbral == u, onClick = { umbral = u; org.arviko.connect.datos.Alertas.ponerUmbral(c, u) },
                label = { Text("$u CUP") }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
    var dias by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.diasAntes(c)) }
    Interruptor("Vencimientos", "Te aviso $dias ${if (dias == 1L) "día" else "días"} antes de que venzan tus datos, bono, minutos, SMS o tu línea.", paquetes) {
        pedirOActivar("paquetes", it)
    }
    if (paquetes) androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 8.dp).testTag("dias-antes"),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        org.arviko.connect.datos.Alertas.DIAS_OPCIONES.forEach { d ->
            androidx.compose.material3.FilterChip(selected = dias == d, onClick = { dias = d; org.arviko.connect.datos.Alertas.ponerDiasAntes(c, d) },
                label = { Text(if (d == 1L) "1 día" else "$d días") }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

/** Copia de seguridad local (archivo JSON donde tú elijas, sin contraseñas) y borrar todo. */
@Composable
private fun TusDatos() {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    var mensaje by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    var borrar by androidx.compose.runtime.remember { mutableStateOf(false) }
    val io = kotlinx.coroutines.Dispatchers.IO
    fun alTerminar() { org.arviko.connect.widget.WidgetSaldo.actualizar(contexto); org.arviko.connect.datos.AvisoRecarga.reprogramar(contexto) }
    val guardar = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) alcance.launch {
            mensaje = kotlinx.coroutines.withContext(io) { runCatching {
                val json = org.arviko.connect.datos.CopiaSeguridad.aJson(org.arviko.connect.datos.CopiaSeguridad.reunir(contexto))
                contexto.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                "Copia guardada. No lleva contraseñas."
            }.getOrElse { "No se pudo guardar la copia." } }
        }
    }
    val abrir = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) alcance.launch {
            mensaje = kotlinx.coroutines.withContext(io) { runCatching {
                val texto = contexto.contentResolver.openInputStream(uri)!!.use { s -> String(s.readBytes().take(2_000_000).toByteArray()) }
                org.arviko.connect.datos.CopiaSeguridad.restaurar(contexto, org.arviko.connect.datos.CopiaSeguridad.deJson(texto))
            }.getOrElse { "Ese archivo no es una copia de ARVIKO Connect." } }
            alTerminar()
        }
    }
    Bloque("Tus datos", Iconos.Datos) {
        Text("Todo se guarda solo en este teléfono. Haz una copia antes de cambiar de móvil: lleva tu agenda, cuentas Nauta (sin contraseña), recargas, compras, favoritos y avisos.",
            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Row(Modifier.padding(top = e.s), horizontalArrangement = Arrangement.spacedBy(e.s)) {
            OutlinedButton(onClick = { guardar.launch(org.arviko.connect.datos.CopiaSeguridad.NOMBRE_ARCHIVO) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Guardar copia") }
            OutlinedButton(onClick = { abrir.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Recuperar") }
        }
        OutlinedButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth().padding(top = e.xs).heightIn(min = 48.dp)) {
            Text("Borrar todo", color = c.error)
        }
        mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = e.xs)) }
    }
    if (borrar) androidx.compose.material3.AlertDialog(onDismissRequest = { borrar = false },
        title = { Text("¿Borrar todo?") },
        text = { Text("Se borran de este teléfono tus cuentas Nauta, agenda, historial, favoritos y avisos. No se puede deshacer. Tu línea y tu saldo en ETECSA no cambian.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = {
            borrar = false
            alcance.launch {
                kotlinx.coroutines.withContext(io) { org.arviko.connect.datos.CopiaSeguridad.borrarTodo(contexto) }
                alTerminar(); mensaje = "Borrado."
            }
        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Borrar todo", color = c.error) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { borrar = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } })
}

/**
 * Lo último que ARVIKO mandó a la red (código, método y SIM), para mandárnoslo si una compra falla.
 * Números, PIN, montos y códigos de recarga salen tapados; solo se guarda en este teléfono.
 */
@Composable
private fun RegistroTecnicoVista() {
    val c = MaterialTheme.colorScheme
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var lineas by remember { mutableStateOf(org.arviko.connect.telefonia.RegistroTecnico.run { iniciar(contexto); lineas() }) }
    Text("Si una compra o consulta falla, copia esto y mándanoslo. No lleva números, PIN ni montos.",
        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    if (lineas.isEmpty()) Text("Aún no hay nada.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp))
    else Text(lineas.takeLast(12).joinToString("\n"), style = MaterialTheme.typography.labelSmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
        modifier = Modifier.padding(top = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        TextButton(onClick = {
            val cb = contexto.getSystemService(android.content.ClipboardManager::class.java)
            cb?.setPrimaryClip(android.content.ClipData.newPlainText("Registro técnico ARVIKO Connect", lineas.joinToString("\n")))
            android.widget.Toast.makeText(contexto, "Copiado", android.widget.Toast.LENGTH_SHORT).show()
        }, enabled = lineas.isNotEmpty()) { Text("Copiar") }
        TextButton(onClick = { org.arviko.connect.telefonia.RegistroTecnico.borrar(); lineas = emptyList() }, enabled = lineas.isNotEmpty()) { Text("Borrar") }
    }
}

@Composable
private fun ListaLogros() {
    val c = androidx.compose.ui.platform.LocalContext.current
    val hechos = remember { org.arviko.connect.datos.Logros.conseguidos(c) }
    val formato = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.forLanguageTag("es")) }
    Text("Se guardan solo en este teléfono.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ElegirTraje(hechos.keys)
    org.arviko.connect.datos.Logro.entries.forEach { l ->
        val cuando = hechos[l]
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            .androidx_semanticaLogro(l.titulo, cuando != null)) {
            MedallaPixel(cuando != null, Modifier.size(36.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(l.titulo, style = MaterialTheme.typography.titleSmall,
                    color = if (cuando != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (cuando != null) l.detalle + " · " + formato.format(java.time.Instant.ofEpochMilli(cuando).atZone(java.time.ZoneId.systemDefault()))
                    else "Por conseguir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Cada logro desbloquea un traje de ARVIKO; el elegido se ve en toda la app y en el widget. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ElegirTraje(logros: Set<org.arviko.connect.datos.Logro>) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val cs = MaterialTheme.colorScheme
    val actual = org.arviko.connect.core.designsystem.LocalTraje.current
    Text("Trajes de ARVIKO", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
    Text("Cada logro desbloquea uno. Toca para ponérselo.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        org.arviko.connect.core.designsystem.Traje.entries.forEach { t ->
            val libre = org.arviko.connect.datos.Trajes.desbloqueado(t, logros)
            val puesto = t == actual
            val falta = org.arviko.connect.datos.Trajes.logroDe(t)?.titulo
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (puesto) cs.primaryContainer else cs.surfaceContainerHigh)
                .selectable(selected = puesto, enabled = libre, role = androidx.compose.ui.semantics.Role.RadioButton) {
                    org.arviko.connect.datos.Trajes.elegir(c, t)
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = t.nombre + when { puesto -> ", puesto"; libre -> ""; else -> ", bloqueado: consigue $falta" }
                }
                .padding(8.dp)) {
                androidx.compose.foundation.layout.Box(Modifier.graphicsLayer { alpha = if (libre) 1f else 0.35f }) {
                    org.arviko.connect.core.designsystem.Mascota(org.arviko.connect.core.designsystem.EstadoMascota.ALEGRE, tamano = 56.dp, traje = t)
                }
                Text(t.nombre, style = MaterialTheme.typography.labelMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = if (libre) cs.onSurface else cs.onSurfaceVariant)
                Text(if (libre) (if (puesto) "Puesto" else "Disponible") else "🔒 $falta", style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

private fun Modifier.androidx_semanticaLogro(titulo: String, hecho: Boolean) =
    this.then(Modifier.semantics(mergeDescendants = true) { contentDescription = "$titulo, " + if (hecho) "conseguido" else "por conseguir" })

/** Medalla de 8×8 píxeles: dorada si se consiguió, gris si falta. */
@Composable
private fun MedallaPixel(hecha: Boolean, modifier: Modifier) {
    val oro = if (hecha) org.arviko.connect.core.designsystem.Marca.Oro else MaterialTheme.colorScheme.outlineVariant
    val cinta = if (hecha) org.arviko.connect.core.designsystem.Marca.AzulClaro else MaterialTheme.colorScheme.outlineVariant
    val brillo = if (hecha) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.outline
    androidx.compose.foundation.Canvas(modifier) {
        val p = size.minDimension / 8
        fun px(x: Int, y: Int, col: androidx.compose.ui.graphics.Color) =
            drawRect(col, androidx.compose.ui.geometry.Offset(x * p, y * p), androidx.compose.ui.geometry.Size(p, p))
        listOf(1 to 0, 2 to 1, 5 to 0, 6 to 1).forEach { (x, y) -> px(x, y, cinta) }
        for (y in 3..7) for (x in 1..6) if (!((y == 3 || y == 7) && (x == 1 || x == 6))) px(x, y, oro)
        px(3, 4, brillo); px(4, 5, brillo)
    }
}
