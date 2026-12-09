package org.arviko.connect.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.contentDescription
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
        // *222# ya trae datos, minutos y SMS: menos códigos, menos espera. Tocar una ficha pide su detalle.
        val lista = listOf(TipoConsulta.SALDO, TipoConsulta.BONO, TipoConsulta.PROXIMA_RECARGA)
            .mapNotNull { tipo -> codigos[idDe(tipo)]?.let { tipo to it.codigo } }
        t?.consultarSeguidas(lista); Unit
    }
    var comprando by remember { mutableStateOf<String?>(null) }
    val tocarFavorito: (String) -> Unit = { id ->
        Favoritos.consulta(id)?.let(consultar)
        Favoritos.plan(id)?.let { comprando = it }
    }
    // Al abrir la app (una vez): si el saldo tiene más de 6 h, se ponen al día saldo y datos, en cola.
    // Solo con el permiso «Teléfono» ya dado: nunca salta un diálogo sin que la persona toque nada.
    val contextoInicio = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(t) {
        if (t == null || AutoActualizar.hecho) return@LaunchedEffect
        AutoActualizar.hecho = true
        val permiso = contextoInicio.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val saldoMs = ultimas[TipoConsulta.SALDO.name]?.fechaMs
        if (AutoActualizar.toca(permiso, saldoMs, System.currentTimeMillis())) {
            t.consultarSeguidas(listOf(TipoConsulta.SALDO).mapNotNull { tipo -> codigos[idDe(tipo)]?.let { tipo to it.codigo } })
        }
    }
    // Un atajo del icono: se atiende una vez.
    LaunchedEffect(Favoritos.pendiente) { Favoritos.pendiente?.let { Favoritos.pendiente = null; tocarFavorito(it) } }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado(saludo(java.time.LocalTime.now().hour), subtitulo = "Tu línea · toca un dato y ARVIKO pregunta a ETECSA")
        if (t != null && (t.sims.size > 1 || t.hayVariasRanuras)) ElegirSim(t)
        AvisoResultado(t?.resultado, { t?.cerrarAviso() })
        PanelLinea(ultimas, recargas, t?.compras()?.value.orEmpty(), t?.enCurso, t?.mascota, actualizarTodo,
            { consultar(TipoConsulta.PROXIMA_RECARGA) }, consultar, Modifier.aparecer(0))
        TusFavoritos(t?.enCurso, tocarFavorito, { irA(Pestana.COMPRAR) }, Modifier.aparecer(1))
        Seccion("Llamadas", Iconos.Llamar, Modifier.aparecer(3)) {
            Llamadas { codigo -> t?.llamar(codigo) }
        }
        Seccion("Transferir y recargar", Iconos.Transferir, Modifier.aparecer(4)) {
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

/** Puesta al día automática al abrir la app: una vez por arranque y solo si los datos son viejos. */
object AutoActualizar {
    var hecho = false
    const val VIEJO_MS = 6 * 3600 * 1000L
    fun toca(permiso: Boolean, ultimoSaldoMs: Long?, ahora: Long) = permiso && (ultimoSaldoMs == null || ahora - ultimoSaldoMs > VIEJO_MS)
}

/* ---------- Favoritos ---------- */

@Composable
private fun TusFavoritos(enCurso: TipoConsulta?, tocar: (String) -> Unit, irAComprar: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = Favoritos.version
    val lista = Favoritos.lista(contexto)
    var editar by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    if (lista.isEmpty()) {
        // Sin favoritos no ocupa sitio: solo un enlace discreto.
        TextButton(onClick = { editar = true }, modifier = modifier.heightIn(min = 48.dp)) {
            Icon(Iconos.Estrella, null, tint = ConnectTheme.estado.aviso, modifier = Modifier.size(18.dp))
            Text("Elegir favoritos", modifier = Modifier.padding(start = 8.dp))
        }
    } else Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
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
            org.arviko.connect.telefonia.abrirSeguro(contexto, android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS), "Abre Ajustes → Redes móviles en tu teléfono.")
        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir ajustes de red", color = color) }
        else -> Unit
    }
}

/* ---------- Panel de la línea ---------- */

/** Un dato del panel se toca para preguntar a ETECSA (con efecto de pulsación). */
@Composable
private fun Modifier.tocable(activo: Boolean, relleno: Boolean = true, alTocar: () -> Unit): Modifier {
    val toque = remember { MutableInteractionSource() }
    return this.clip(RoundedCornerShape(16.dp)).rebote(toque)
        .clickable(enabled = activo, interactionSource = toque, indication = androidx.compose.material3.ripple(),
            role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Consultar", onClick = alTocar)
        .then(if (relleno) Modifier.padding(horizontal = 6.dp, vertical = 4.dp) else Modifier)
}

@Composable
private fun PanelLinea(
    ultimas: Map<String, ConsultaGuardada>,
    apuntadas: List<org.arviko.connect.datos.RecargaApuntada>,
    compras: List<org.arviko.connect.datos.CompraApuntada>,
    enCurso: TipoConsulta?,
    mascota: EstadoMascota?,
    actualizar: () -> Unit,
    consultarFecha: () -> Unit,
    consultar: (TipoConsulta) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val hoy = LocalDate.now()
    val ahora = System.currentTimeMillis()
    val saldo = ultimas[TipoConsulta.SALDO.name]
    val bono = ultimas[TipoConsulta.BONO.name]
    val fecha = ultimas[TipoConsulta.PROXIMA_RECARGA.name]
    val recarga = estadoRecarga(fecha?.respuesta, apuntadas.map { Recarga(LocalDate.ofEpochDay(it.diaEpoca), it.importeCup) }, hoy)
    val planes = remember { org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes }
    fun queda(tipo: TipoConsulta, valor: Cantidad?) = fraccionQueda(tipo, valor, compras, apuntadas, planes)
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
                    }, tamano = 64.dp)
                }
            }
            Row(verticalAlignment = Alignment.Top) {
                val vSaldo = principalDe(TipoConsulta.SALDO, saldo?.respuesta)?.cantidad
                Indicador("Saldo", vSaldo, saldo, ahora,
                    venceDe(TipoConsulta.SALDO, saldo), Modifier.weight(1f).tocable(enCurso == null) { consultar(TipoConsulta.SALDO) },
                    queda(TipoConsulta.SALDO, vSaldo), cargando = enCurso != null)
                Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(84.dp).background(c.outlineVariant))
                Indicador("Bono", principalDe(TipoConsulta.BONO, bono?.respuesta)?.cantidad, bono, ahora,
                    venceDe(TipoConsulta.BONO, bono), Modifier.weight(1f).tocable(enCurso == null) { consultar(TipoConsulta.BONO) },
                    cargando = enCurso != null)
            }
            // Lo que queda de los planes (de la última consulta de cada uno).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Datos" to TipoConsulta.DATOS, "Minutos" to TipoConsulta.VOZ, "SMS" to TipoConsulta.SMS).forEach { (titulo, tipo) ->
                    val (p, consulta) = recursoDe(tipo, saldo, ultimas[tipo.name])
                    Surface(color = c.surfaceContainerHigh, shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).tocable(enCurso == null, relleno = false) { consultar(tipo) }) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp).semantics(mergeDescendants = true) {},
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(titulo, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 1)
                            // Aro de lo que queda frente a lo último comprado; sin referencia, aro neutro.
                            val fr = queda(tipo, p?.cantidad)
                            AroQueda(fr, p != null, icono = when (tipo) { TipoConsulta.DATOS -> Iconos.Datos; TipoConsulta.VOZ -> Iconos.Llamar; else -> Iconos.Mensaje },
                                modifier = Modifier.padding(vertical = 6.dp))
                            if (p == null && enCurso != null) Destello(Modifier.width(56.dp).height(20.dp))
                            else Text(p?.cantidad?.texto() ?: if (consulta != null) "Sin plan" else "—", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Text(p?.vence?.let { "vence ${FECHA_CORTA.format(it)}" } ?: consulta?.let { antiguedad(it.fechaMs, ahora) } ?: "Toca para ver",
                                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
            ChipRecarga(recarga, hoy, fecha == null, consultarFecha)
            // Consultas sueltas: para quien solo quiere ver una cosa sin «Actualizar todo».
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Triple("Saldo", Iconos.Saldo) { consultar(TipoConsulta.SALDO) },
                    Triple("Bono", Iconos.Bono) { consultar(TipoConsulta.BONO) },
                    Triple("Recarga", Iconos.Recargar, consultarFecha)).forEach { (texto, icono, accion) ->
                    androidx.compose.material3.FilledTonalButton(onClick = accion, enabled = enCurso == null,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        androidx.compose.material3.Icon(icono, null, Modifier.size(18.dp))
                        Text(texto, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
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
private fun Indicador(titulo: String, valor: Cantidad?, consulta: ConsultaGuardada?, ahora: Long, vence: LocalDate?, modifier: Modifier,
    queda: Float? = null, cargando: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        when {
            valor is Cantidad.Dinero -> Row(verticalAlignment = Alignment.Bottom) {
                CifraAnimada(cantidadTexto(valor.centimos / 100.0), MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = CIFRAS), FontWeight.Bold)
                Text(" ${valor.moneda}", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, maxLines = 1, softWrap = false,
                    modifier = Modifier.padding(bottom = 4.dp))
            }
            valor != null -> Text(valor.texto(), style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.Bold)
            consulta != null -> Text("Ver aviso", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
            cargando -> Destello(Modifier.width(110.dp).height(32.dp))
            else -> Text("—", style = MaterialTheme.typography.headlineMedium, color = c.onSurfaceVariant)
        }
        queda?.let { BarraQueda(it) }
        vence?.let { Chip("Vence ${FECHA_CORTA.format(it)}", c.secondaryContainer, c.onSecondaryContainer) }
        Text(consulta?.let { antiguedad(it.fechaMs, ahora) } ?: if (cargando) "Preguntando a ETECSA…" else "Toca para ver",
            style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
    }
}

/** Barra de lo que queda (frente a lo último comprado o recargado); ámbar si queda poco. */
@Composable
private fun BarraQueda(fraccion: Float, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val quieta = sinAnimaciones()
    val f by androidx.compose.animation.core.animateFloatAsState(fraccion, if (quieta) tween(0) else tween(700), label = "queda")
    val color = if (fraccion < 0.25f) ConnectTheme.estado.aviso else c.secondary
    androidx.compose.material3.LinearProgressIndicator(progress = { f }, color = color, trackColor = c.surfaceContainerHighest,
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
        modifier = modifier.fillMaxWidth().height(6.dp).semantics { stateDescription = "Queda el ${(fraccion * 100).toInt()} %" })
}

/**
 * Cuánto queda (0..1) frente a lo último que la persona compró (datos, minutos, SMS) o recargó (saldo).
 * Sin compra o recarga apuntada no hay referencia: null y no se dibuja nada (no se inventa).
 */
fun fraccionQueda(tipo: TipoConsulta, valor: Cantidad?, compras: List<org.arviko.connect.datos.CompraApuntada>,
    recargas: List<org.arviko.connect.datos.RecargaApuntada>, planes: List<org.arviko.connect.core.catalog.Plan>): Float? {
    if (valor == null) return null
    val porId = planes.associateBy { it.id }
    fun ultimo(con: (org.arviko.connect.core.catalog.Contenido) -> Long?) =
        compras.sortedByDescending { it.fechaMs }.firstNotNullOfOrNull { porId[it.productoId]?.contenido?.let(con) }?.takeIf { it > 0 }
    val (actual, ref) = when {
        tipo == TipoConsulta.SALDO && valor is Cantidad.Dinero ->
            valor.centimos to (recargas.maxByOrNull { it.diaEpoca }?.importeCup?.times(100)?.takeIf { it > 0 } ?: return null)
        tipo == TipoConsulta.DATOS && valor is Cantidad.Datos -> valor.bytes to ((ultimo { it.datosMb } ?: return null) * 1024 * 1024)
        tipo == TipoConsulta.VOZ && valor is Cantidad.Tiempo -> valor.segundos to ((ultimo { it.vozMin?.toLong() } ?: return null) * 60)
        tipo == TipoConsulta.SMS && valor is Cantidad.Mensajes -> valor.cantidad.toLong() to (ultimo { it.sms?.toLong() } ?: return null)
        else -> return null
    }
    return (actual.toFloat() / ref).coerceIn(0f, 1f)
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

/* ---------- Secciones que se abren ---------- */

/** Sección de Inicio siempre abierta (Roz: nada de desplegables aquí; se desliza y se ve todo). */
@Composable
private fun Seccion(titulo: String, icono: ImageVector, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(26.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconoEnCaja(icono, c.primaryContainer, c.onPrimaryContainer, 40.dp)
                Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() })
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { contenido() }
        }
    }
}

/* ---------- Llamadas ---------- */

@Composable
private fun Llamadas(llamar: (String) -> Unit) {
    val contexto = LocalContext.current
    var prefijo by remember { mutableStateOf("") }
    val elegir = rememberElegirContacto { k ->
        if (k == null) return@rememberElegirContacto // cancelado: no se hace nada
        val n = numeroParaLlamar(k.numero)
        if (n == null) android.widget.Toast.makeText(contexto, "Ese contacto no tiene un número que se pueda usar.", android.widget.Toast.LENGTH_LONG).show()
        else llamar(prefijo + n)
    }
    Column {
        FilaLlamada("Llamar", "Abre el teléfono para marcar", Iconos.Llamar) {
            org.arviko.connect.telefonia.abrirSeguro(contexto, android.content.Intent(android.content.Intent.ACTION_DIAL),
                "Este teléfono no tiene marcador.")
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FilaLlamada("Llamar a cobro revertido", "Paga quien recibe la llamada. Elige el contacto", Iconos.Asterisco) { prefijo = "*99"; elegir() }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FilaLlamada("Llamada con número oculto", "No ven tu número. Elige el contacto", Iconos.Oculto) { prefijo = "#31#"; elegir() }
    }
}

/** «+53 5 123-4567» → «51234567»: solo cifras, sin el 53 delante; los 8 últimos. Null si no hay bastantes. */
internal fun numeroParaLlamar(texto: String): String? {
    var d = texto.filter(Char::isDigit)
    if (d.startsWith("0053")) d = d.drop(4) else if (d.startsWith("53") && d.length > 8) d = d.drop(2)
    return if (d.length >= 8) d.takeLast(8) else null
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
    // Código de la tarjeta: como el PIN, solo en memoria.
    var codigo by remember { mutableStateOf("") }
    var resumen by rememberSaveable { mutableStateOf<String?>(null) }
    var anotando by rememberSaveable { mutableStateOf(false) }
    var alias by rememberSaveable { mutableStateOf("") }
    var guardarFrecuente by rememberSaveable { mutableStateOf(false) }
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
        // Compacto: destinatario en una fila; monto y PIN lado a lado; un solo botón.
        OutlinedTextField(numero, { numero = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(16) },
            label = { Text("Número Cubacel") }, singleLine = true, isError = numero.isNotBlank() && destino == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
            trailingIcon = { TextButton(onClick = elegir, modifier = Modifier.heightIn(min = 48.dp)) { Text("Contactos") } })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(monto, { monto = it.filter(Char::isDigit).take(6) }, label = { Text("Monto CUP") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(8) }, label = { Text("PIN") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.weight(1f).semantics { contentDescription = "PIN de transferencia. ARVIKO no lo guarda." })
        }
        // Montos rápidos (en CUP): reparten el ancho y nunca se cortan.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("25", "50", "100", "200").forEach { m ->
                FilterChip(selected = monto == m, onClick = { monto = m }, label = {
                    Text(m, maxLines = 1, softWrap = false, modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "$m CUP" })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(guardarFrecuente, role = Role.Switch) { guardarFrecuente = it }) {
            Text("Guardar en frecuentes", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(guardarFrecuente, onCheckedChange = null)
        }
        if (guardarFrecuente) OutlinedTextField(alias, { alias = it.take(30) }, label = { Text("Nombre (opcional)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        val toque = remember { MutableInteractionSource() }
        val enviando = telefonia?.transfiriendo == true
        Button(onClick = { resumen = "transferir" }, enabled = destino != null && cup != null && pin.length in 4..8 && !enviando,
            interactionSource = toque, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).rebote(toque)) {
            Text(if (enviando) "Transfiriendo…" else cup?.let { "Transferir $it CUP" } ?: "Transferir")
        }
        var cambiandoClave by remember { mutableStateOf(false) }
        TextButton(onClick = { cambiandoClave = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cambiar clave de transferencia") }
        if (cambiandoClave) DialogoCambiarClave({ cambiandoClave = false }) { vieja, nueva ->
            cambiandoClave = false
            if (telefonia?.cambiarClave(vieja, nueva) != true)
                android.widget.Toast.makeText(contexto, "Revisa las claves (4 a 8 cifras) o espera a que termine la consulta.", android.widget.Toast.LENGTH_LONG).show()
        }

        // Recarga con tarjeta: su propia tarjeta pequeña.
        Surface(color = c.surfaceContainerHigh, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recargar con tarjeta", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(codigo, { codigo = it.filter(Char::isDigit).take(20) }, label = { Text("Código") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Código de la tarjeta" })
                    val toque2 = remember { MutableInteractionSource() }
                    Button(onClick = { resumen = "recargar" }, enabled = codigo.length >= 10, interactionSource = toque2,
                        modifier = Modifier.heightIn(min = 56.dp).rebote(toque2)) { Text("Recargar") }
                }
                TextButton(onClick = { anotando = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Anotar una recarga que ya hice") }
            }
        }
    }

    telefonia?.resultadoTransferencia?.let { r ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { telefonia.cerrarTransferencia() },
            title = { Text(r.titulo) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                r.detalle?.let { Text(it) }
                if (!r.exito && r.respuesta.isNotBlank()) Text("«${r.respuesta}»", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            } },
            confirmButton = { TextButton(onClick = { telefonia.cerrarTransferencia() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Entendido") } },
            dismissButton = { if (telefonia.hayPlanB) TextButton(onClick = { telefonia.transferenciaAlMarcador() },
                modifier = Modifier.heightIn(min = 48.dp)) { Text("No salió: usar el marcador") } })
    }
    when (resumen) {
        "transferir" -> if (destino != null && cup != null) HojaResumen(
            titulo = "Revisa la transferencia",
            lineas = listOf("Vas a transferir $cup CUP a ${numeroOculto(destino)}", "Desde $simTexto"),
            nota = "Se abre la ventana de ETECSA con la transferencia; allí ves si se hizo. El PIN no se guarda." +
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
            val no = telefonia?.transferir(destino, cup, clave) ?: "La línea no está lista. Prueba otra vez."
            if (no != null) android.widget.Toast.makeText(contexto, no, android.widget.Toast.LENGTH_LONG).show()
        }
        "recargar" -> HojaResumen(
            titulo = "Revisa la recarga",
            lineas = listOf("Código terminado en ${codigo.takeLast(4)}", "En $simTexto"),
            nota = "ARVIKO envía el código a ETECSA y te enseña la respuesta. El código no se guarda." +
                if (!TRANSFERENCIA_VERIFICADA) " Es una función nueva: si ETECSA contesta algo raro, cuéntanoslo." else "",
            confirmar = "Recargar ahora",
            alCerrar = { resumen = null },
        ) {
            val clave = codigo.toCharArray(); codigo = ""; resumen = null
            if (telefonia == null || !telefonia.recargar(clave)) {
                android.widget.Toast.makeText(contexto, "Espera un poco antes de volver a intentarlo.", android.widget.Toast.LENGTH_LONG).show()
            }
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

/** Cambiar la clave de transferencia. Las claves solo viven en memoria (remember) y se borran al enviar. */
@Composable
private fun DialogoCambiarClave(alCerrar: () -> Unit, alCambiar: (CharArray, CharArray) -> Unit) {
    var vieja by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    val bien = { t: String -> t.length in 4..8 }
    AlertDialog(onDismissRequest = alCerrar,
        title = { Text("Cambiar clave de transferencia") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Si nunca la cambiaste, la clave de fábrica suele ser 1234.", style = MaterialTheme.typography.bodySmall)
            listOf(Triple("Clave actual", vieja) { v: String -> vieja = v }, Triple("Clave nueva", nueva) { v: String -> nueva = v }).forEach { (t, v, poner) ->
                OutlinedTextField(v, { poner(it.filter(Char::isDigit).take(8)) }, label = { Text(t) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            }
            Text("Se abre la ventana de ETECSA con el cambio; allí ves si se hizo. ARVIKO no guarda ninguna clave.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } },
        confirmButton = { Button(onClick = {
            val a = vieja.toCharArray(); val b = nueva.toCharArray(); vieja = ""; nueva = ""; alCambiar(a, b)
        }, enabled = bien(vieja) && bien(nueva) && vieja != nueva, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cambiar") } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } })
}

/** «Buenos días», «Buenas tardes» o «Buenas noches» según la hora. */
internal fun saludo(hora: Int) = when (hora) {
    in 5..11 -> "Buenos días"
    in 12..19 -> "Buenas tardes"
    else -> "Buenas noches"
}

/** Hueco que brilla suave mientras llega la respuesta (quieto con «Reducir animaciones»). */
@Composable
internal fun Destello(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val quieta = sinAnimaciones()
    val a = if (quieta) 0.5f else androidx.compose.animation.core.rememberInfiniteTransition(label = "destello").animateFloat(0.25f, 0.6f,
        androidx.compose.animation.core.infiniteRepeatable(tween(800), androidx.compose.animation.core.RepeatMode.Reverse), label = "a").value
    Box(modifier.graphicsLayer { alpha = a }.background(c.onSurfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
        .semantics { contentDescription = "Cargando" })
}

/** Aro de lo que queda: color de la marca (ámbar si queda poco); gris si no hay con qué comparar. */
@Composable
private fun AroQueda(fraccion: Float?, conValor: Boolean, icono: ImageVector, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val quieta = sinAnimaciones()
    val f by androidx.compose.animation.core.animateFloatAsState(fraccion ?: if (conValor) 1f else 0f,
        if (quieta) androidx.compose.animation.core.snap() else tween(700), label = "aro")
    val color = when {
        fraccion == null -> c.outline
        fraccion < 0.25f -> ConnectTheme.estado.aviso
        else -> c.secondary
    }
    Box(modifier.size(52.dp).semantics { fraccion?.let { stateDescription = "Queda el ${(it * 100).toInt()} %" } }, contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator(progress = { f }, modifier = Modifier.fillMaxSize(), color = color,
            trackColor = c.outlineVariant.copy(alpha = 0.5f), strokeWidth = 5.dp, gapSize = 0.dp)
        androidx.compose.material3.Icon(icono, null, tint = color, modifier = Modifier.size(20.dp))
    }
}
