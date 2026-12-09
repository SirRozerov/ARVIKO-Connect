package org.arviko.connect.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import org.arviko.connect.datos.RepositorioDestinatarios
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.designsystem.sinAnimaciones
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.core.parser.Recarga
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.antiguedad
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/*
 * Inicio: todo se hace tocando. Ningún código USSD se enseña para copiarlo: cada botón manda su
 * consulta, ARVIKO reacciona mientras espera y el resultado sale arriba («Tu saldo es de…»).
 * La respuesta original de ETECSA está a un toque.
 */

@Composable
fun PantallaInicio(irA: (Pestana) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTelefonia.current
    val e = ConnectTheme.espaciado
    val catalogo = remember { CargadorCatalogo.incluido() }
    val codigos = remember { catalogo.codigos.associateBy { it.id } }
    val ultimas = t?.ultimas()?.value.orEmpty().associateBy { it.tipo }
    val recargas = t?.recargas()?.value.orEmpty()
    val consultar: (TipoConsulta) -> Unit = { tipo ->
        codigos[idDe(tipo)]?.let { t?.consultar(tipo, it.codigo) }
    }
    val actualizarTodo: () -> Unit = {
        // En cola: el motor deja al menos 5 s entre cada código para que ETECSA no conteste «Error Temporal».
        val lista = listOf(TipoConsulta.SALDO, TipoConsulta.BONO, TipoConsulta.DATOS, TipoConsulta.VOZ, TipoConsulta.SMS,
            TipoConsulta.PROXIMA_RECARGA)
            .mapNotNull { tipo -> codigos[idDe(tipo)]?.let { tipo to it.codigo } }
        t?.consultarSeguidas(lista); Unit
    }
    var abierta by rememberSaveable { mutableStateOf<String?>("planes") }
    var comprando by remember { mutableStateOf<String?>(null) }
    val tocarFavorito: (String) -> Unit = { id ->
        Favoritos.consulta(id)?.let(consultar)
        Favoritos.plan(id)?.let { comprando = it }
    }
    // Un atajo del icono: se atiende una vez.
    LaunchedEffect(Favoritos.pendiente) { Favoritos.pendiente?.let { Favoritos.pendiente = null; tocarFavorito(it) } }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado("Tu línea", subtitulo = "Toca y ARVIKO pregunta a ETECSA por ti")
        if (t != null && (t.sims.size > 1 || t.hayVariasRanuras)) ElegirSim(t)
        AvisoResultado(t?.resultado, { t?.cerrarAviso() })
        PanelLinea(ultimas, recargas, t?.enCurso, t?.mascota, actualizarTodo,
            { consultar(TipoConsulta.PROXIMA_RECARGA) }, Modifier.aparecer(0))
        TusFavoritos(t?.enCurso, tocarFavorito, { irA(Pestana.COMPRAR) }, Modifier.aparecer(1))
        Acciones(t?.enCurso, Modifier.aparecer(1)) { a ->
            when (a) {
                Accion.SALDO -> consultar(TipoConsulta.SALDO)
                Accion.BONO -> consultar(TipoConsulta.BONO)
                Accion.DATOS -> consultar(TipoConsulta.DATOS)
                Accion.FECHA -> consultar(TipoConsulta.PROXIMA_RECARGA)
                Accion.TRANSFERIR, Accion.RECARGAR -> abierta = "recarga"
            }
        }
        Seccion("Mis planes", Iconos.Datos, abierta == "planes", { abierta = if (abierta == "planes") null else "planes" }, Modifier.aparecer(2)) {
            MisPlanes(ultimas, t?.enCurso, consultar)
        }
        Seccion("Llamadas", Iconos.Llamar, abierta == "llamadas", { abierta = if (abierta == "llamadas") null else "llamadas" }, Modifier.aparecer(3)) {
            Llamadas { prefijo -> t?.marcar(prefijo) }
        }
        Seccion("Recarga y transferencia", Iconos.Transferir, abierta == "recarga", { abierta = if (abierta == "recarga") null else "recarga" }, Modifier.aparecer(4)) {
            RecargaYTransferencia(
                simTexto = t?.sim?.let { if ((t.sims.size) > 1) "SIM ${it.ranura} · ${it.nombre}" else it.nombre } ?: "tu SIM",
                abrirMenuTransferir = { codigos["menu_transferencias"]?.let { t?.marcar(it.codigo) } },
                abrirMenuRecarga = { codigos["menu_recarga"]?.let { t?.marcar(it.codigo) } },
                alAnotar = { dia, importe -> t?.anotarRecarga(dia, importe) },
            )
        }
        TarjetaNauta({ irA(Pestana.NAUTA) }, Modifier.aparecer(5))
    }
    comprando?.let { DialogoComprarPlan(it) { comprando = null } }
}

/* ---------- Favoritos ---------- */

@Composable
private fun TusFavoritos(enCurso: TipoConsulta?, tocar: (String) -> Unit, irAComprar: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = Favoritos.version
    val lista = Favoritos.lista(contexto)
    var editar by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Iconos.Estrella, null, tint = ConnectTheme.estado.aviso, modifier = Modifier.size(20.dp))
                Text("Tus favoritos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = 8.dp))
                TextButton(onClick = { editar = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (lista.isEmpty()) "Elegir" else "Editar") }
            }
            if (lista.isEmpty()) {
                Text("Fija tus consultas y planes de siempre: salen aquí y al mantener pulsado el icono de ARVIKO.",
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            } else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lista.forEach { id ->
                    val toque = remember { MutableInteractionSource() }
                    val ocupado = Favoritos.consulta(id) != null && Favoritos.consulta(id) == enCurso
                    androidx.compose.material3.AssistChip(onClick = { tocar(id) }, interactionSource = toque,
                        label = { Text(if (ocupado) "Consultando…" else Favoritos.nombre(id)) },
                        leadingIcon = { Icon(if (Favoritos.plan(id) != null) Iconos.Comprar else Iconos.Saldo, null, Modifier.size(18.dp)) },
                        modifier = Modifier.heightIn(min = 48.dp).rebote(toque))
                }
            }
        }
    }
    if (editar) AlertDialog(onDismissRequest = { editar = false },
        title = { Text("Tus favoritos") },
        text = { Column {
            Text("Consultas", style = MaterialTheme.typography.labelLarge)
            Favoritos.CONSULTAS.forEach { (tipo, nombre) ->
                val id = Favoritos.deConsulta(tipo)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = androidx.compose.ui.semantics.Role.Checkbox) { Favoritos.alternar(contexto, id) }) {
                    androidx.compose.material3.Checkbox(checked = id in lista, onCheckedChange = null)
                    Text(nombre)
                }
            }
            Text("Para fijar un plan, toca su estrella en Comprar.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp))
            lista.filter { Favoritos.plan(it) != null }.forEach { id ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Favoritos.nombre(id), modifier = Modifier.weight(1f))
                    TextButton(onClick = { Favoritos.alternar(contexto, id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Quitar") }
                }
            }
        } },
        confirmButton = { TextButton(onClick = { editar = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Listo") } },
        dismissButton = { TextButton(onClick = { editar = false; irAComprar() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ir a Comprar") } })
}

private fun idDe(tipo: TipoConsulta) = when (tipo) {
    TipoConsulta.SALDO -> "saldo"
    TipoConsulta.BONO -> "bono"
    TipoConsulta.DATOS -> "datos"
    TipoConsulta.VOZ -> "voz"
    TipoConsulta.SMS -> "sms"
    TipoConsulta.AMIGOS -> "amigos"
    TipoConsulta.VALIDACION -> "validacion"
    TipoConsulta.PROXIMA_RECARGA -> "proxima_recarga"
}

/* ---------- Aviso de arriba ---------- */

@Composable
private fun AvisoResultado(r: ResultadoConsulta?, cerrar: () -> Unit) {
    val quieta = sinAnimaciones()
    var verRespuesta by remember(r?.cuando) { mutableStateOf(false) }
    // Se va solo a los 8 s, salvo que la persona esté leyendo la respuesta.
    LaunchedEffect(r?.cuando, verRespuesta) { if (r != null && !verRespuesta) { delay(8000); cerrar() } }
    AnimatedVisibility(r != null,
        enter = if (quieta) fadeIn(tween(0)) else slideInVertically { -it / 2 } + fadeIn(),
        exit = if (quieta) fadeOut(tween(0)) else slideOutVertically { -it / 2 } + fadeOut()) {
        val ultimo = remember { mutableStateOf(r) }.apply { if (r != null) value = r }.value ?: return@AnimatedVisibility
        val c = MaterialTheme.colorScheme
        val estado = ConnectTheme.estado
        val fondo = if (ultimo.correcto) estado.bienFondo else c.errorContainer
        val texto = if (ultimo.correcto) estado.bien else c.onErrorContainer
        Surface(color = fondo, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mascota(if (ultimo.correcto) EstadoMascota.EXITO else EstadoMascota.ERROR, tamano = 48.dp)
                    Text(ultimo.mensaje, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = texto,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                    TextButton(onClick = cerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cerrar", color = texto) }
                }
                if (ultimo.correcto) TextButton(onClick = { verRespuesta = !verRespuesta }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (verRespuesta) "Ocultar respuesta" else "Ver respuesta de ETECSA", color = texto)
                } else {
                    // El motivo, claro, y una salida.
                    Text(ultimo.respuesta, style = MaterialTheme.typography.bodyMedium, color = texto, modifier = Modifier.padding(top = 4.dp))
                    SalidaError(ultimo, texto, cerrar)
                }
                AnimatedVisibility(verRespuesta) {
                    Surface(color = c.surface.copy(alpha = 0.6f), shape = RoundedCornerShape(14.dp)) {
                        Text(ultimo.respuesta, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SalidaError(r: ResultadoConsulta, color: Color, cerrar: () -> Unit) {
    val t = LocalTelefonia.current
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val codigo = r.codigo
    when (r.salida) {
        org.arviko.connect.telefonia.Salida.REINTENTAR -> if (codigo != null)
            TextButton(onClick = { cerrar(); t?.consultar(r.tipo, codigo) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reintentar", color = color) }
        org.arviko.connect.telefonia.Salida.MARCADOR -> Row {
            if (codigo != null) TextButton(onClick = { cerrar(); t?.consultar(r.tipo, codigo) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reintentar", color = color) }
            if (codigo != null) TextButton(onClick = { cerrar(); t?.marcar(codigo) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Usar el marcador", color = color) }
        }
        org.arviko.connect.telefonia.Salida.AJUSTES_RED -> TextButton(onClick = {
            runCatching { contexto.startActivity(android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS)) }
        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir ajustes de red", color = color) }
        else -> Unit
    }
}

/* ---------- Panel de la línea ---------- */

@Composable
private fun PanelLinea(
    ultimas: Map<String, ConsultaGuardada>,
    apuntadas: List<org.arviko.connect.datos.RecargaApuntada>,
    enCurso: TipoConsulta?,
    mascota: EstadoMascota?,
    actualizar: () -> Unit,
    consultarFecha: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val hoy = LocalDate.now()
    val ahora = System.currentTimeMillis()
    val saldo = ultimas[TipoConsulta.SALDO.name]
    val bono = ultimas[TipoConsulta.BONO.name]
    val fecha = ultimas[TipoConsulta.PROXIMA_RECARGA.name]
    val recarga = estadoRecarga(fecha?.respuesta, apuntadas.map { Recarga(LocalDate.ofEpochDay(it.diaEpoca), it.importeCup) }, hoy)
    val brillo by animateColorAsState(if (enCurso != null) c.primary.copy(alpha = 0.28f) else c.primary.copy(alpha = 0.14f), label = "brillo")

    Surface(shape = RoundedCornerShape(30.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.background(Brush.verticalGradient(listOf(brillo, Color.Transparent))).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val contexto = androidx.compose.ui.platform.LocalContext.current
            val umbral = remember { org.arviko.connect.datos.Alertas.umbralCup(contexto) }
            val animo = animoSaldo(saldo?.respuesta, umbral)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tu línea hoy", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                    fraseAnimo(animo, umbral)?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                            color = if (animo == Animo.PREOCUPADO) ConnectTheme.estado.aviso else ConnectTheme.estado.bien)
                    }
                }
                // key: al cambiar el ánimo la animación vuelve a empezar (salta de alegría o se preocupa).
                androidx.compose.runtime.key(animo) {
                    Mascota(mascota ?: when (animo) {
                        Animo.SIN_DATOS -> EstadoMascota.VACIO
                        Animo.CONTENTO -> EstadoMascota.EXITO
                        Animo.PREOCUPADO -> EstadoMascota.ERROR
                    }, tamano = 48.dp)
                }
            }
            Row(verticalAlignment = Alignment.Top) {
                Indicador("Saldo", principalDe(TipoConsulta.SALDO, saldo?.respuesta)?.cantidad, saldo, ahora,
                    venceDe(TipoConsulta.SALDO, saldo), Modifier.weight(1f))
                Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(84.dp).background(c.outlineVariant))
                Indicador("Bono", principalDe(TipoConsulta.BONO, bono?.respuesta)?.cantidad, bono, ahora,
                    venceDe(TipoConsulta.BONO, bono), Modifier.weight(1f))
            }
            // Lo que queda de los planes (de la última consulta de cada uno).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Datos" to TipoConsulta.DATOS, "Minutos" to TipoConsulta.VOZ, "SMS" to TipoConsulta.SMS).forEach { (titulo, tipo) ->
                    val consulta = ultimas[tipo.name]
                    val p = principalDe(tipo, consulta?.respuesta)
                    Surface(color = c.surfaceContainerHigh, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}) {
                            Text(titulo, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 1)
                            Text(p?.cantidad?.texto() ?: if (consulta != null) "Sin plan" else "—", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(p?.vence?.let { "vence ${FECHA_CORTA.format(it)}" } ?: consulta?.let { antiguedad(it.fechaMs, ahora) } ?: "Sin consultar",
                                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 2)
                        }
                    }
                }
            }
            ChipRecarga(recarga, hoy, fecha == null, consultarFecha)
            val quieta = sinAnimaciones()
            AnimatedVisibility(enCurso != null, enter = if (quieta) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                exit = if (quieta) fadeOut(tween(0)) else shrinkVertically() + fadeOut()) {
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text("Consultando a ETECSA…", style = MaterialTheme.typography.labelLarge, color = c.primary)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp), color = c.primary, trackColor = c.surfaceContainerHighest)
                }
            }
            val toque = remember { MutableInteractionSource() }
            OutlinedButton(onClick = actualizar, enabled = enCurso == null, interactionSource = toque,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).rebote(toque)) {
                Icon(Iconos.Reloj, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Actualizar todo", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

private fun venceDe(tipo: TipoConsulta, c: ConsultaGuardada?): LocalDate? = principalDe(tipo, c?.respuesta)?.vence

@Composable
private fun Indicador(titulo: String, valor: Cantidad?, consulta: ConsultaGuardada?, ahora: Long, vence: LocalDate?, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titulo.uppercase(), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, letterSpacing = MaterialTheme.typography.labelMedium.letterSpacing * 2)
        when {
            valor is Cantidad.Dinero -> Row(verticalAlignment = Alignment.Bottom) {
                CifraAnimada(cantidadTexto(valor.centimos / 100.0), MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = CIFRAS), FontWeight.Bold)
                Text(" ${valor.moneda}", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(bottom = 4.dp))
            }
            valor != null -> Text(valor.texto(), style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.Bold)
            consulta != null -> Text("Ver aviso", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
            else -> Text("—", style = MaterialTheme.typography.headlineMedium, color = c.onSurfaceVariant)
        }
        vence?.let { Chip("Vence ${FECHA_CORTA.format(it)}", c.secondaryContainer, c.onSecondaryContainer) }
        Text(consulta?.let { antiguedad(it.fechaMs, ahora) } ?: "Sin consultar", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
    }
}

@Composable
private fun Chip(texto: String, fondo: Color, color: Color, icono: ImageVector? = null) {
    Surface(color = fondo, contentColor = color, shape = CircleShape) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            icono?.let { Icon(it, contentDescription = null, modifier = Modifier.size(14.dp).padding(end = 0.dp)); Spacer(Modifier.width(6.dp)) }
            Text(texto, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ChipRecarga(estado: EstadoRecarga?, hoy: LocalDate, estimado: Boolean, consultar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val est = ConnectTheme.estado
    val (texto, fondo, color) = when (estado) {
        null -> Triple("¿Cuándo puedo recargar? Toca para saberlo", c.surfaceContainerHighest, c.onSurface)
        is EstadoRecarga.Bloqueada -> Triple("Recarga después del ${FECHA_CORTA.format(estado.posteriorA)} · " +
            textosRecarga(estado, hoy).second!!.lowercase() + if (estado.estimado) " (estimado)" else "", est.avisoFondo, est.aviso)
        is EstadoRecarga.Disponible -> Triple("Ya puedes recargar" + if (estado.estimado) " (estimado)" else "", est.bienFondo, est.bien)
        is EstadoRecarga.SinInterpretar -> Triple("Fecha de recarga por confirmar · toca para ver", c.surfaceContainerHighest, c.onSurface)
    }
    val toque = remember { MutableInteractionSource() }
    Surface(onClick = consultar, color = fondo, contentColor = color, shape = RoundedCornerShape(16.dp), interactionSource = toque,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).rebote(toque)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Iconos.Recargar, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/* ---------- Acciones ---------- */

private enum class Accion(val titulo: String, val icono: ImageVector, val tipo: TipoConsulta?) {
    SALDO("Saldo", Iconos.Saldo, TipoConsulta.SALDO),
    BONO("Bono", Iconos.Bono, TipoConsulta.BONO),
    DATOS("Datos", Iconos.Datos, TipoConsulta.DATOS),
    FECHA("Fecha de recarga", Iconos.Reloj, TipoConsulta.PROXIMA_RECARGA),
    TRANSFERIR("Transferir", Iconos.Transferir, null),
    RECARGAR("Recargar", Iconos.Recargar, null),
}

@Composable
private fun Acciones(enCurso: TipoConsulta?, modifier: Modifier = Modifier, alPulsar: (Accion) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Accion.entries.chunked(3).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { a -> BotonAccion(a, a.tipo != null && a.tipo == enCurso, enCurso != null && a.tipo != null, Modifier.weight(1f)) { alPulsar(a) } }
            }
        }
    }
}

/** Botón redondo: se hunde al pulsar, gira un aro mientras ETECSA responde. */
@Composable
private fun BotonAccion(a: Accion, consultando: Boolean, ocupado: Boolean, modifier: Modifier, alPulsar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val toque = remember { MutableInteractionSource() }
    val fondo by animateColorAsState(if (consultando) c.primary else c.primaryContainer, label = "fondo")
    val icono by animateColorAsState(if (consultando) c.onPrimary else c.onPrimaryContainer, label = "icono")
    Surface(onClick = alPulsar, enabled = !ocupado || consultando, shape = RoundedCornerShape(24.dp), color = c.surfaceContainer,
        interactionSource = toque, modifier = modifier.heightIn(min = 104.dp).rebote(toque)
            .semantics { role = Role.Button; if (consultando) stateDescription = "Consultando" }) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Surface(color = fondo, contentColor = icono, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(a.icono, contentDescription = null, modifier = Modifier.size(24.dp)) }
                }
                if (consultando) CircularProgressIndicator(Modifier.size(48.dp), color = c.secondary, strokeWidth = 3.dp)
            }
            Text(a.titulo, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/* ---------- Secciones que se abren ---------- */

@Composable
private fun Seccion(titulo: String, icono: ImageVector, abierta: Boolean, alternar: () -> Unit, modifier: Modifier = Modifier,
    contenido: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val giro by animateFloatAsState(if (abierta) 90f else 0f, if (sinAnimaciones()) tween(0) else tween(220), label = "giro")
    Surface(shape = RoundedCornerShape(26.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column {
            val toque = remember { MutableInteractionSource() }
            Surface(onClick = alternar, color = Color.Transparent, interactionSource = toque,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { stateDescription = if (abierta) "Abierta" else "Cerrada" }) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconoEnCaja(icono, c.primaryContainer, c.onPrimaryContainer, 40.dp)
                    Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() })
                    Icon(Iconos.Flecha, contentDescription = null, modifier = Modifier.rotate(giro))
                }
            }
            AnimatedVisibility(abierta, enter = if (sinAnimaciones()) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                exit = if (sinAnimaciones()) fadeOut(tween(0)) else shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { contenido() }
            }
        }
    }
}

@Composable
private fun MisPlanes(ultimas: Map<String, ConsultaGuardada>, enCurso: TipoConsulta?, consultar: (TipoConsulta) -> Unit) {
    val planes = listOf(
        Triple("Datos", Iconos.Datos, TipoConsulta.DATOS), Triple("Minutos", Iconos.Llamar, TipoConsulta.VOZ),
        Triple("SMS", Iconos.Info, TipoConsulta.SMS), Triple("Plan Amigo", Iconos.Bono, TipoConsulta.AMIGOS),
    )
    val ahora = System.currentTimeMillis()
    // Con letra grande, una columna: así «Consultar» no se parte.
    val porFila = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        planes.chunked(porFila).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { (titulo, icono, tipo) ->
                    val consulta = ultimas[tipo.name]
                    val valor = principalDe(tipo, consulta?.respuesta)
                    PlanMedidor(titulo, icono, valor?.cantidad?.texto() ?: if (consulta != null) "Ver aviso" else "Consultar",
                        listOfNotNull(valor?.vence?.let { "vence ${FECHA_CORTA.format(it)}" }, consulta?.let { antiguedad(it.fechaMs, ahora) }).joinToString(" · "),
                        tieneValor = valor != null, consultando = enCurso == tipo, ocupado = enCurso != null, modifier = Modifier.weight(1f)) { consultar(tipo) }
                }
            }
        }
        Text("Tocar un plan pregunta a ETECSA y lo pone al día.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Plan con un aro que se llena al tener dato y da vueltas mientras se consulta. */
@Composable
private fun PlanMedidor(titulo: String, icono: ImageVector, valor: String, detalle: String, tieneValor: Boolean,
    consultando: Boolean, ocupado: Boolean, modifier: Modifier, alPulsar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val lleno by animateFloatAsState(if (tieneValor) 1f else 0f, if (sinAnimaciones()) tween(0) else tween(700), label = "aro")
    val toque = remember { MutableInteractionSource() }
    Surface(onClick = alPulsar, enabled = !ocupado, color = c.surfaceContainerHigh, shape = RoundedCornerShape(20.dp), interactionSource = toque,
        modifier = modifier.heightIn(min = 96.dp).rebote(toque)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (consultando) CircularProgressIndicator(Modifier.size(44.dp), color = c.secondary, strokeWidth = 3.dp)
                else CircularProgressIndicator(progress = { lleno }, modifier = Modifier.size(44.dp), color = c.secondary,
                    trackColor = c.surfaceContainerHighest, strokeWidth = 3.dp)
                Icon(icono, contentDescription = null, modifier = Modifier.size(20.dp), tint = c.primary)
            }
            Column(Modifier.padding(start = 10.dp).semantics(mergeDescendants = true) {}) {
                Text(titulo, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Text(valor, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.SemiBold)
                if (detalle.isNotEmpty()) Text(detalle, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
        }
    }
}

/* ---------- Llamadas ---------- */

@Composable
private fun Llamadas(marcar: (String) -> Unit) {
    var prefijo by remember { mutableStateOf("") }
    val elegir = rememberElegirContacto { k -> marcar(prefijo + (k?.numero?.let { numeroCubacel(it) ?: it.filter { ch -> ch.isDigit() || ch == '+' } } ?: "")) }
    Column {
        FilaLlamada("Llamar", "Abre el teléfono para marcar", Iconos.Llamar) { marcar("") }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FilaLlamada("Llamar a cobro revertido", "Paga quien recibe la llamada. Elige el contacto", Iconos.Asterisco) { prefijo = "*99"; elegir() }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FilaLlamada("Llamada con número oculto", "No ven tu número. Elige el contacto", Iconos.Oculto) { prefijo = "#31#"; elegir() }
    }
}

@Composable
private fun FilaLlamada(titulo: String, detalle: String, icono: ImageVector, alPulsar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val toque = remember { MutableInteractionSource() }
    Surface(onClick = alPulsar, color = Color.Transparent, interactionSource = toque, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).rebote(toque)) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconoEnCaja(icono, c.secondaryContainer, c.onSecondaryContainer, 40.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text(titulo, style = MaterialTheme.typography.bodyLarge)
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

/* ---------- Recarga y transferencia ---------- */

@Composable
private fun RecargaYTransferencia(simTexto: String, abrirMenuTransferir: () -> Unit, abrirMenuRecarga: () -> Unit,
    alAnotar: (LocalDate, Long) -> Unit) {
    val c = MaterialTheme.colorScheme
    val telefonia = LocalTelefonia.current
    val contexto = LocalContext.current
    var numero by rememberSaveable { mutableStateOf("") }
    var monto by rememberSaveable { mutableStateOf("") }
    // PIN: solo en memoria (remember, NO rememberSaveable: no va al estado guardado de Android).
    var pin by remember { mutableStateOf("") }
    var codigo by rememberSaveable { mutableStateOf("") }
    var resumen by rememberSaveable { mutableStateOf<String?>(null) }
    var anotando by rememberSaveable { mutableStateOf(false) }
    var alias by rememberSaveable { mutableStateOf("") }
    var guardarFrecuente by rememberSaveable { mutableStateOf(true) }
    var gestionando by rememberSaveable { mutableStateOf(false) }
    val agenda = remember { RepositorioDestinatarios.de(contexto) }
    val frecuentes by remember { agenda.frecuentes() }.collectAsState(emptyList())
    val alcance = rememberCoroutineScope()
    val elegir = rememberElegirContacto { k ->
        k?.let { numero = numeroCubacel(it.numero) ?: it.numero.filter(Char::isDigit); alias = it.nombre.orEmpty() }
    }
    val destino = numeroCubacel(numero)
    val cup = monto.toLongOrNull()?.takeIf { it in 1..100_000 }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Transferir saldo", style = MaterialTheme.typography.titleSmall)
        if (frecuentes.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                frecuentes.forEach { d ->
                    FilterChip(selected = numeroCubacel(numero) == d.numero, onClick = { numero = d.numero; alias = d.alias },
                        label = { Text(d.alias.ifBlank { numeroOculto(d.numero) }) }, modifier = Modifier.heightIn(min = 48.dp))
                }
                TextButton(onClick = { gestionando = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Editar") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(numero, { numero = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(16) },
                label = { Text("Número Cubacel") }, singleLine = true, isError = numero.isNotBlank() && destino == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.weight(1f))
            TextButton(onClick = elegir, modifier = Modifier.heightIn(min = 48.dp).padding(start = 6.dp)) { Text("Contactos") }
        }
        OutlinedTextField(monto, { monto = it.filter(Char::isDigit).take(6) }, label = { Text("Monto en CUP") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(guardarFrecuente, role = Role.Checkbox) { guardarFrecuente = it }) {
            Checkbox(guardarFrecuente, onCheckedChange = null)
            Text("Guardar en frecuentes", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
        }
        if (guardarFrecuente) OutlinedTextField(alias, { alias = it.take(30) }, label = { Text("Nombre (opcional)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(8) }, label = { Text("PIN de transferencia") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            supportingText = { Text("ARVIKO no lo guarda: se borra al terminar.") }, modifier = Modifier.fillMaxWidth())
        val toque = remember { MutableInteractionSource() }
        val enviando = telefonia?.transfiriendo == true
        Button(onClick = { resumen = "transferir" }, enabled = destino != null && cup != null && pin.length in 4..8 && !enviando,
            interactionSource = toque, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).rebote(toque)) {
            Text(if (enviando) "Transfiriendo…" else "Revisar transferencia")
        }
        TextButton(onClick = abrirMenuTransferir, modifier = Modifier.heightIn(min = 48.dp)) { Text("¿No tienes PIN? Créalo en el menú de ETECSA") }

        HorizontalDivider(color = c.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
        Text("Recargar con tarjeta", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(codigo, { codigo = it.filter(Char::isDigit).take(20) }, label = { Text("Código de la tarjeta") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth())
        val toque2 = remember { MutableInteractionSource() }
        OutlinedButton(onClick = { resumen = "recargar" }, enabled = codigo.length >= 10, interactionSource = toque2,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).rebote(toque2)) { Text("Revisar recarga") }
        TextButton(onClick = { anotando = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Anotar una recarga que ya hice") }
    }

    telefonia?.resultadoTransferencia?.let { r ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { telefonia.resultadoTransferencia = null },
            title = { Text(r.titulo) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                r.detalle?.let { Text(it) }
                if (!r.exito && r.respuesta.isNotBlank()) Text("«${r.respuesta}»", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            } },
            confirmButton = { TextButton(onClick = { telefonia.resultadoTransferencia = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Entendido") } })
    }
    when (resumen) {
        "transferir" -> if (destino != null && cup != null) HojaResumen(
            titulo = "Revisa la transferencia",
            lineas = listOf("Vas a transferir $cup CUP a ${numeroOculto(destino)}", "Desde $simTexto"),
            nota = "ARVIKO envía la transferencia a ETECSA con tu PIN y te enseña la respuesta. El PIN no se guarda." +
                if (!TRANSFERENCIA_VERIFICADA) " Es una función nueva: si ETECSA contesta algo raro, cuéntanoslo." else "",
            confirmar = "Transferir $cup CUP ahora",
            alCerrar = { resumen = null },
            extra = if (guardarFrecuente) {
                { Text("Se guardará en frecuentes" + alias.trim().let { if (it.isNotEmpty()) " como «$it»" else "" } + ".",
                    style = MaterialTheme.typography.bodySmall, color = c.secondary) }
            } else null,
        ) {
            if (guardarFrecuente) alcance.launch { agenda.anotar(destino, alias) }
            val clave = pin.toCharArray(); pin = ""; resumen = null
            if (telefonia == null || !telefonia.transferir(destino, cup, clave)) {
                android.widget.Toast.makeText(contexto, "Espera un poco antes de otra transferencia.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
        "recargar" -> HojaResumen(
            titulo = "Revisa la recarga",
            lineas = listOf("Código terminado en ${codigo.takeLast(4)}", "En $simTexto"),
            nota = "Se abrirá el menú oficial de recargas de ETECSA con el código copiado: pégalo cuando te lo pida. ARVIKO no guarda el código.",
            confirmar = "Recargar",
            alCerrar = { resumen = null },
        ) {
            // Marcado como sensible: Android no lo enseña en la vista previa del portapapeles.
            val clip = ClipData.newPlainText("Código de recarga", codigo).apply {
                description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            }
            contexto.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
            codigo = ""; resumen = null; abrirMenuRecarga()
        }
    }
    if (anotando) DialogoAnotarRecarga({ anotando = false }) { dia, importe -> alAnotar(dia, importe); anotando = false }
    if (gestionando) AlertDialog(onDismissRequest = { gestionando = false },
        title = { Text("Destinatarios frecuentes") },
        text = {
            Column {
                Text("Se guardan solo en este teléfono.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                frecuentes.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(listOf(d.alias, numeroOculto(d.numero)).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { alcance.launch { agenda.borrar(d.numero) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Quitar") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { gestionando = false }) { Text("Listo") } })
}

@Composable
private fun HojaResumen(titulo: String, lineas: List<String>, nota: String, confirmar: String, alCerrar: () -> Unit,
    extra: (@Composable () -> Unit)? = null, alConfirmar: () -> Unit) {
    AlertDialog(onDismissRequest = alCerrar,
        icon = { Mascota(EstadoMascota.CARGANDO, tamano = 56.dp) },
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lineas.forEachIndexed { i, l ->
                    Text(l, style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (i == 0) FontWeight.SemiBold else null)
                }
                Text(nota, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                extra?.invoke()
            }
        },
        confirmButton = { Button(onClick = alConfirmar, modifier = Modifier.heightIn(min = 48.dp)) { Text(confirmar) } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } })
}

@Composable
private fun DialogoAnotarRecarga(alCerrar: () -> Unit, alGuardar: (LocalDate, Long) -> Unit) {
    val formato = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    var fecha by rememberSaveable { mutableStateOf(LocalDate.now().format(formato)) }
    var importe by rememberSaveable { mutableStateOf("") }
    val dia = runCatching { LocalDate.parse(fecha.trim(), formato) }.getOrNull()?.takeIf { !it.isAfter(LocalDate.now()) }
    val cup = importe.trim().toLongOrNull()?.takeIf { it in 1..100_000 }
    AlertDialog(onDismissRequest = alCerrar,
        title = { Text("Anotar recarga") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Si ETECSA no responde, ARVIKO calcula la fecha con lo que apuntes aquí (estimado).",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha (dd-mm-aaaa)") }, singleLine = true,
                    isError = dia == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(importe, { importe = it.filter(Char::isDigit) }, label = { Text("Importe en CUP") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = { Button(onClick = { if (dia != null && cup != null) alGuardar(dia, cup) }, enabled = dia != null && cup != null) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
}

/* ---------- Nauta ---------- */

/** Solo si hay una sesión apuntada con el contador; si no, nada. */
@Composable
private fun TarjetaNauta(abrir: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val inicio = remember { ContadorSesion.inicio(contexto) } ?: return
    Bloque("Sesión Nauta abierta", Iconos.Wifi, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
            Text("Empezó ${antiguedad(inicio, System.currentTimeMillis())}. Recuerda cerrarla en la ventana oficial.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = abrir, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Ir a Nauta") }
        }
    }
}
