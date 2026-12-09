package org.arviko.connect.ui

import kotlinx.coroutines.launch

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

/** Ajustes (pestaña «Más»). Solo la apariencia funciona de verdad; lo demás es de muestra. */
@Composable
fun PantallaAjustes(apariencia: AjustesApariencia, alCambiarApariencia: (AjustesApariencia) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado("Ajustes")

        LocalTelefonia.current?.let { t ->
            Bloque("SIM", Iconos.Movil) {
                Text("Con cuál consulta ARVIKO.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = e.s))
                ElegirSim(t)
            }
        }

        // Lo que antes estaba en «Móvil».
        Historial()
        TuRed()
        MensajesEtecsa()

        Bloque("Permisos", Iconos.Candado) {
            EstadoPermisos()
        }

        Bloque("Alertas", Iconos.Info) {
            InterruptorDiaRecarga()
            AlertasDeSaldo()
        }

        // Mismo orden y nombres que en ARVIKO Shop.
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
        }

        Bloque("Avanzado", Iconos.Asterisco) {
            CodigosDeCompra()
        }

        InformacionUtil()
        EnlacesOficiales()
        TusDatos()

        Bloque("Acerca de", Iconos.Info) {
            Surface(color = ConnectTheme.estado.avisoFondo, contentColor = ConnectTheme.estado.aviso, shape = RoundedCornerShape(14.dp)) {
                Text("ARVIKO no es una app oficial de ETECSA. Solo te ayuda a usar los códigos y canales oficiales.",
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(12.dp))
            }
            Fila("Licencia", "GPL-3.0 (código abierto)")
            Text("Mascota", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = e.s))
            Row(Modifier.fillMaxWidth().padding(top = e.xs), horizontalArrangement = Arrangement.SpaceBetween) {
                EstadoMascota.entries.forEach { estado ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Mascota(estado, tamano = 64.dp)
                        Text(estado.nombreCorto(), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
            }
        }
        org.arviko.connect.acerca.BloqueActualizacion()
        org.arviko.connect.acerca.BloqueSiguenos()
    }
}

private fun EstadoMascota.nombreCorto() = when (this) {
    EstadoMascota.CARGANDO -> "Cargando"
    EstadoMascota.EXITO -> "Éxito"
    EstadoMascota.ERROR -> "Error"
    EstadoMascota.VACIO -> "Vacío"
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
@Composable
private fun AlertasDeSaldo() {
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
    Interruptor("Paquetes por vencer", "Te aviso ${org.arviko.connect.datos.Alertas.DIAS_ANTES} días antes de que venzan tus datos, bono, minutos o SMS.", paquetes) {
        pedirOActivar("paquetes", it)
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
