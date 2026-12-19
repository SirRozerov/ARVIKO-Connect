package org.arviko.connect.ui

import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import org.arviko.connect.core.designsystem.esNegroPuro
import org.arviko.connect.core.designsystem.LocalCompacto
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableIntStateOf
import org.arviko.connect.datos.UltimosNumeros
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.luminance
import org.arviko.connect.core.designsystem.Marca
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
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
import androidx.compose.material3.LocalTextStyle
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
    val contextoAviso = androidx.compose.ui.platform.LocalContext.current
    val sinLinea = {
        android.widget.Toast.makeText(contextoAviso, "Este teléfono no tiene línea móvil lista: ARVIKO no puede preguntar a ETECSA.",
            android.widget.Toast.LENGTH_LONG).show()
    }
    val consultar: (TipoConsulta) -> Unit = { tipo ->
        if (t == null) sinLinea() else codigos[idDe(tipo)]?.let { t.consultar(tipo, it.codigo) }
    }
    // *222# no dice nada de la Bolsa Diaria: solo *222*328# la trae (Roz, 11 dic 2026). Va detrás, en la misma cola,
    // y solo si *222# salió bien.
    val verSaldo: () -> Unit = {
        val lista = listOf(TipoConsulta.SALDO, TipoConsulta.DATOS).mapNotNull { tipo -> codigos[idDe(tipo)]?.let { tipo to it.codigo } }
        if (t == null) sinLinea() else t.consultarSeguidas(lista, calladas = setOf(TipoConsulta.DATOS))
    }
    val actualizarTodo: () -> Unit = {
        // En cola: el motor deja al menos 5 s entre cada código para que ETECSA no conteste «Error Temporal».
        // *222# ya trae datos, minutos y SMS; *222*328# añade la Bolsa Diaria. Tocar una ficha pide su detalle.
        val lista = listOf(TipoConsulta.SALDO, TipoConsulta.DATOS, TipoConsulta.BONO, TipoConsulta.PROXIMA_RECARGA)
            .mapNotNull { tipo -> codigos[idDe(tipo)]?.let { tipo to it.codigo } }
        if (t == null) sinLinea() else t.consultarSeguidas(lista, calladas = setOf(TipoConsulta.DATOS)); Unit
    }
    var comprando by remember { mutableStateOf<String?>(null) }
    val tocarFavorito: (String) -> Unit = { id ->
        Favoritos.consulta(id)?.let(consultar)
        Favoritos.plan(id)?.let { comprando = it }
    }
    val contextoInicio = androidx.compose.ui.platform.LocalContext.current
    androidx.lifecycle.compose.LifecycleResumeEffect(t) { t?.alVolver(); t?.revisarEspera(); onPauseOrDispose { } }
    // Un atajo del icono (u otra app) solo abre ARVIKO: la consulta espera al toque de la persona. Regla fija de Roz.
    var consultaDeAtajo by remember { mutableStateOf<TipoConsulta?>(null) }
    LaunchedEffect(Favoritos.pendiente) {
        Favoritos.pendiente?.let { id ->
            Favoritos.pendiente = null
            Favoritos.consulta(id)?.let { consultaDeAtajo = it }
            Favoritos.plan(id)?.let { comprando = it }
        }
    }
    consultaDeAtajo?.let { tipo ->
        AlertDialog(onDismissRequest = { consultaDeAtajo = null },
            title = { Text("¿Consultar ${Favoritos.nombre(Favoritos.deConsulta(tipo)).lowercase()}?") },
            text = { Text("ARVIKO pregunta a ETECSA solo cuando tú lo pides.") },
            confirmButton = { BotonPrincipal(onClick = { consultaDeAtajo = null; consultar(tipo) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Consultar") } },
            dismissButton = { TextButton(onClick = { consultaDeAtajo = null }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
    }

    var hoja by rememberSaveable { mutableStateOf<String?>(null) }
    var editarFavoritos by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        // Encabezado premium: saludo pequeño y «Tu línea hoy» grande; la SIM en pastilla.
        val compacto = LocalCompacto.current
        Column(Modifier.fillMaxWidth()) {
            if (!compacto) Text(saludo(java.time.LocalTime.now().hour), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Tu línea hoy", style = if (compacto) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() })
        }
        if (t != null && (t.sims.size > 1 || t.hayVariasRanuras)) ElegirSim(t)
        AvisoResultado(t?.resultado, { t?.cerrarAviso() })
        if (t != null) AvisosDeEspera(t, verSaldo)
        org.arviko.connect.acerca.TarjetaVersionNueva()
        @Suppress("UNUSED_VARIABLE") val vpi = org.arviko.connect.datos.Preferencias.version
        val sencillo = org.arviko.connect.datos.Preferencias.modoSencillo(contextoInicio)
        val ocultoInicio = org.arviko.connect.datos.Preferencias.ocultarMontos(contextoInicio)
        val compras = t?.compras()?.value.orEmpty()
        var detalle by rememberSaveable { mutableStateOf(false) }
        PanelLinea(ultimas, recargas, compras, t?.enCurso, t?.mascota, t?.fiesta ?: 0, actualizarTodo,
            { consultar(TipoConsulta.PROXIMA_RECARGA) }, consultar, Modifier.aparecer(0), verSaldo, verDetalle = { detalle = true })
        if (detalle) DetalleLinea(ultimas, t?.enCurso, actualizarTodo) { detalle = false }
        if (sencillo) {
            BotonesSencillos({ consultar(TipoConsulta.SALDO) }, { hoja = "recargar" }, { hoja = "llamadas" }, {
                org.arviko.connect.telefonia.abrirSeguro(contextoInicio, android.content.Intent(android.content.Intent.ACTION_DIAL), "No hay marcador en este teléfono.")
            }, ocupado = t?.enCurso != null)
            TextButton(onClick = { org.arviko.connect.datos.Preferencias.ponerModoSencillo(contextoInicio, false) },
                modifier = Modifier.heightIn(min = 48.dp).align(Alignment.CenterHorizontally).pulsable()) { Text("Ver todo (salir del modo sencillo)") }
        } else {
        val hoyInicio = LocalDate.now()
        @Suppress("UNUSED_VARIABLE") val vbi = org.arviko.connect.datos.BloquesInicio.version
        org.arviko.connect.datos.BloquesInicio.visibles(contextoInicio).forEachIndexed { i, bloque ->
        val orden = (i / 2 + 1).coerceAtMost(3)
        when (bloque) {
        org.arviko.connect.datos.BloqueInicio.RESUMEN -> if (tocaResumen(hoyInicio, org.arviko.connect.datos.Preferencias.resumenVisto(contextoInicio))) {
            val historial = t?.historial()?.value.orEmpty()
            val mesPasado = java.time.YearMonth.from(hoyInicio).minusMonths(1)
            val r = remember(historial, compras) {
                resumenMes(mesPasado, historial, compras, org.arviko.connect.datos.HistorialNauta.lista(contextoInicio))
            }
            if (!r.vacio) TarjetaTuMes(r, ocultoInicio, { org.arviko.connect.datos.Preferencias.ponerResumenVisto(contextoInicio, mesPasado.toString()) })
        }
        org.arviko.connect.datos.BloqueInicio.ALCANCE -> {
        val planesAlcance = remember { catalogo.planes }
        saldoCupDe(ultimas[TipoConsulta.SALDO.name]?.respuesta)?.let { centimos ->
            @Suppress("UNUSED_VARIABLE") val vp = org.arviko.connect.datos.Preferencias.version
            val conBolsa = bolsaVigente(ultimas[TipoConsulta.DATOS.name], System.currentTimeMillis()) != null
            LineaAlcance(remember(centimos, conBolsa) { queMeAlcanza(centimos, planesSinBolsa(planesAlcance, conBolsa)) }, { irA(Pestana.COMPRAR) }, Modifier.aparecer(orden),
                oculto = org.arviko.connect.datos.Preferencias.ocultarMontos(contextoInicio))
        }
        }
        org.arviko.connect.datos.BloqueInicio.ACCESOS -> AccesosRapidos(abrir = { hoja = it }, irA = irA, editar = { editarFavoritos = true }, modifier = Modifier.aparecer(orden))
        org.arviko.connect.datos.BloqueInicio.FAVORITOS -> TusFavoritos(t?.enCurso, tocarFavorito, { irA(Pestana.COMPRAR) }, editarFavoritos, { editarFavoritos = it }, Modifier.aparecer(orden))
        org.arviko.connect.datos.BloqueInicio.NAUTA -> TarjetaNauta({ irA(Pestana.NAUTA) }, Modifier.aparecer(orden))
        org.arviko.connect.datos.BloqueInicio.PROXIMOS -> {
        val recargaDesde = (estadoRecarga(ultimas[TipoConsulta.PROXIMA_RECARGA.name]?.respuesta,
            recargas.map { Recarga(LocalDate.ofEpochDay(it.diaEpoca), it.importeCup) }, hoyInicio) as? EstadoRecarga.Bloqueada)?.desde
        BloqueProximosDias(proximosDias(ultimas, recargaDesde, hoyInicio), hoyInicio, System.currentTimeMillis(), Modifier.aparecer(orden))
        }
        }
        }
        }
    }
    // Transferir, recargar y llamar: en hojas compactas, no en formularios largos en Inicio.
    hoja?.let { cual ->
        HojaInicio(alCerrar = { hoja = null }) {
            when (cual) {
                "llamadas" -> { TituloHoja("Llamadas", Iconos.Llamar); Llamadas { codigo -> t?.llamar(codigo) } }
                "pedir" -> { TituloHoja("Pedir saldo", Iconos.Mensaje); HojaPedirSaldo() }
                "adelanto" -> HojaAdelanto(t?.sim?.let { org.arviko.connect.datos.SimsPersonales.etiqueta(contextoInicio, it, t.sims.size > 1) } ?: "tu SIM") { cup -> t?.adelantarSaldo(cup) ?: "La línea no está lista. Prueba otra vez." }
                else -> RecargaYTransferencia(
                    parte = cual,
                    simTexto = t?.sim?.let { org.arviko.connect.datos.SimsPersonales.etiqueta(contextoInicio, it, t.sims.size > 1) } ?: "tu SIM",
                    abrirMenuTransferir = { codigos["menu_transferencias"]?.let { avisarSiHay(contextoInicio, t?.marcarMenuDinero(it.codigo)) } },
                    abrirMenuRecarga = { codigos["menu_recarga"]?.let { avisarSiHay(contextoInicio, t?.marcarMenuDinero(it.codigo)) } },
                    alAnotar = { dia, importe -> t?.anotarRecarga(dia, importe) },
                )
            }
        }
    }
    comprando?.let { DialogoComprarPlan(it) { comprando = null } }
}

// Aparte de PantallaInicio: la cuenta atrás cambia cada segundo y así solo se redibuja este aviso.
@Composable
private fun AvisosDeEspera(t: Telefonia, verSaldo: () -> Unit) {
    val espera = segundosDeEspera(t)
    if (t.saldoPorVer) SaldoPorVer(t.enCurso == null, espera, verSaldo, { t.olvidarSaldoPorVer() })
    else if (espera > 0) AvisoEspera(espera)
}

@Composable
private fun segundosDeEspera(t: Telefonia): Long {
    var s by remember { androidx.compose.runtime.mutableLongStateOf(t.segundosDeEspera()) }
    LaunchedEffect(t.esperaHasta) {
        while (true) { s = t.segundosDeEspera(); if (s == 0L) break; delay(250) }
    }
    return s
}

internal fun textoEspera(segundos: Long) = "Espera $segundos s: ETECSA aún está terminando la operación anterior. Luego vuelve a tocar."

@Composable
private fun AvisoEspera(segundos: Long) {
    Surface(shape = RoundedCornerShape(20.dp), color = colorDeAviso(ConnectTheme.estado.avisoFondo), contentColor = ConnectTheme.estado.aviso,
        modifier = Modifier.fillMaxWidth().testTag("aviso-espera").cristal(RoundedCornerShape(20.dp), ConnectTheme.estado.avisoFondo)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Iconos.Reloj, null, modifier = Modifier.size(22.dp))
            Text(textoEspera(segundos), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = CIFRAS),
                modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun SaldoPorVer(libre: Boolean, espera: Long, ver: () -> Unit, ahoraNo: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colorDeAviso(c.secondaryContainer),
        modifier = Modifier.fillMaxWidth().testTag("saldo-por-ver").cristal(RoundedCornerShape(24.dp), c.secondaryContainer)) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(if (espera > 0) "ETECSA está terminando la operación. Podrás ver tu saldo nuevo en $espera s."
                else "Toca para ver tu saldo nuevo", style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = CIFRAS),
                color = c.onSecondaryContainer)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = ahoraNo, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ahora no") }
                androidx.compose.material3.FilledTonalButton(onClick = ver, enabled = libre && espera == 0L,
                    modifier = Modifier.heightIn(min = 48.dp).pulsable(libre && espera == 0L)) { Text(if (espera > 0) "Ver saldo en $espera s" else "Ver saldo") }
            }
        }
    }
}

/* ---------- Favoritos ---------- */

@Composable
private fun TusFavoritos(enCurso: TipoConsulta?, tocar: (String) -> Unit, irAComprar: () -> Unit, editar: Boolean,
    alEditar: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = Favoritos.version
    val lista = Favoritos.lista(contexto)
    val c = MaterialTheme.colorScheme
    // Sin favoritos no ocupa sitio: se eligen con «Editar» de Accesos rápidos.
    if (lista.isNotEmpty()) Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer,
        border = bordeTarjeta(), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Iconos.Estrella, null, tint = ConnectTheme.estado.aviso, modifier = Modifier.size(20.dp))
                Text("Tus favoritos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = 8.dp))
                TextButton(onClick = { alEditar(true) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Editar") }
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
    if (editar) AlertDialog(onDismissRequest = { alEditar(false) },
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
                    TextButton(onClick = { Favoritos.alternar(contexto, id) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Quitar") }
                }
            }
        } },
        confirmButton = { TextButton(onClick = { alEditar(false) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Listo") } },
        dismissButton = { TextButton(onClick = { alEditar(false); irAComprar() }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ir a Comprar") } })
}

/** La bolsa del último *222*328#, mientras pueda seguir valiendo: en uso, sus horas; sin empezar, 3 días. */
internal fun bolsaVigente(datos: ConsultaGuardada?, ahora: Long): org.arviko.connect.core.parser.BolsaDiaria? {
    val b = org.arviko.connect.core.parser.bolsaDiaria(datos?.respuesta) ?: return null
    val horas = if (b.activa) (b.horas ?: 24) else 72
    return b.takeIf { ahora - datos!!.fechaMs < horas * 3_600_000L }
}

/** Con una Bolsa Diaria ya comprada no tiene sentido proponer otra. */
internal fun planesSinBolsa(planes: List<org.arviko.connect.core.catalog.Plan>, conBolsa: Boolean): List<org.arviko.connect.core.catalog.Plan> =
    if (conBolsa) planes.filterNot { it.id.startsWith("datos-diaria") } else planes

internal fun idDe(tipo: TipoConsulta) = when (tipo) {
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
    LaunchedEffect(r?.cuando, verRespuesta) { if (r != null && !verRespuesta && !esEtecsaOcupada(r)) { delay(8000); cerrar() } }
    val vista = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(r?.cuando) { r?.let { vibrar(vista, it.correcto) } }
    AnimatedVisibility(r != null,
        enter = if (quieta) fadeIn(tween(0)) else slideInVertically { -it / 2 } + fadeIn(),
        exit = if (quieta) fadeOut(tween(0)) else slideOutVertically { -it / 2 } + fadeOut()) {
        val ultimo = remember { mutableStateOf(r) }.apply { if (r != null) value = r }.value ?: return@AnimatedVisibility
        val c = MaterialTheme.colorScheme
        val estado = ConnectTheme.estado
        val fondo = if (ultimo.correcto) estado.bienFondo else c.errorContainer
        val texto = if (ultimo.correcto) estado.bien else c.onErrorContainer
        Surface(color = colorDeAviso(fondo), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()
            .cristal(RoundedCornerShape(22.dp), fondo).semantics { liveRegion = LiveRegionMode.Polite }) {
            val compacto = LocalCompacto.current
            val botonCerrar = @Composable {
                TextButton(onClick = cerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cerrar", color = texto) }
            }
            val botonRespuesta = @Composable {
                TextButton(onClick = { verRespuesta = !verRespuesta }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) {
                    Text(if (verRespuesta) "Ocultar respuesta" else "Ver respuesta de ETECSA", color = texto)
                }
            }
            Column(if (compacto) Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 2.dp) else Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // La mascota ya reacciona en la tarjeta del saldo: aquí no se repite.
                    Text(ultimo.mensaje, style = if (compacto) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, color = texto, modifier = Modifier.weight(1f).padding(end = 12.dp))
                    if (!compacto || !ultimo.correcto) botonCerrar()
                }
                if (ultimo.correcto) {
                    if (compacto) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { botonRespuesta(); botonCerrar() }
                    else botonRespuesta()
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

internal val PASOS = listOf("Enviando", "ETECSA responde", "Guardado")

@Composable
private fun PasosConsulta(paso: Int) {
    FlowRow(Modifier.padding(end = 12.dp, bottom = 4.dp).testTag("pasos-consulta").semantics(mergeDescendants = true) {
        contentDescription = PASOS.getOrElse(paso - 1) { "" }
    }) {
        PASOS.forEachIndexed { i, nombre ->
            val hecho = i < paso
            val actual = i == paso - 1
            // La raya va pegada a su paso: si la fila se parte, no queda colgando al final.
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) Box(Modifier.padding(horizontal = 6.dp).width(14.dp).height(2.dp)
                    .background(if (hecho) Color.White else Color.White.copy(alpha = 0.3f)))
                Text((if (hecho && !(actual && paso == 1)) "✓ " else "") + nombre, style = MaterialTheme.typography.labelMedium,
                    color = if (hecho) Color.White else BLANCO_70.copy(alpha = 0.6f),
                    fontWeight = if (actual) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}

internal fun esEtecsaOcupada(r: ResultadoConsulta) = !r.correcto &&
    (r.respuesta == org.arviko.connect.telefonia.ETECSA_OCUPADA || r.respuesta == org.arviko.connect.telefonia.ETECSA_SIN_RESPUESTA)
internal const val ESPERA_OCUPADA_S = 60L

@Composable
private fun SalidaError(r: ResultadoConsulta, color: Color, cerrar: () -> Unit) {
    val t = LocalTelefonia.current
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val codigo = r.codigo
    var faltan by remember(r.cuando) { androidx.compose.runtime.mutableLongStateOf(if (esEtecsaOcupada(r)) ESPERA_OCUPADA_S else 0L) }
    LaunchedEffect(r.cuando) {
        if (esEtecsaOcupada(r)) while (true) {
            faltan = (ESPERA_OCUPADA_S - (System.nanoTime() - r.cuando) / 1_000_000_000L).coerceAtLeast(0L)
            if (faltan == 0L) break
            delay(500)
        }
    }
    when (r.salida) {
        org.arviko.connect.telefonia.Salida.REINTENTAR -> if (codigo != null)
            TextButton(onClick = { cerrar(); t?.consultar(r.tipo, codigo) }, enabled = faltan == 0L, modifier = Modifier.heightIn(min = 48.dp).testTag("reintentar").pulsable(faltan == 0L)) {
                Text(if (faltan > 0) "Reintentar en $faltan s" else "Reintentar", color = if (faltan > 0) color.copy(alpha = 0.6f) else color,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = CIFRAS))
            }
        org.arviko.connect.telefonia.Salida.MARCADOR -> Row {
            if (codigo != null) TextButton(onClick = { cerrar(); t?.consultar(r.tipo, codigo) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Reintentar", color = color) }
            if (codigo != null) TextButton(onClick = { cerrar(); t?.marcar(codigo) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Usar el marcador", color = color) }
        }
        org.arviko.connect.telefonia.Salida.AJUSTES_RED -> TextButton(onClick = {
            org.arviko.connect.telefonia.abrirSeguro(contexto, android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS), "Abre Ajustes → Redes móviles en tu teléfono.")
        }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Abrir ajustes de red", color = color) }
        else -> Unit
    }
}

/* ---------- Panel de la línea ---------- */

/** Un dato del panel se toca para preguntar a ETECSA (con efecto de pulsación). */
@Composable
private fun Modifier.tocable(activo: Boolean, relleno: Boolean = true, etiqueta: String = "Consultar", alTocar: () -> Unit): Modifier {
    val toque = remember { MutableInteractionSource() }
    // Sin relleno no se recorta: las esquinas redondas se comían la primera letra y los bordes de las barras.
    return this.then(if (relleno) Modifier.clip(RoundedCornerShape(16.dp)) else Modifier).rebote(toque)
        .clickable(enabled = activo, interactionSource = toque, indication = androidx.compose.material3.ripple(),
            role = androidx.compose.ui.semantics.Role.Button, onClickLabel = etiqueta, onClick = alTocar)
        .then(if (relleno) Modifier.padding(horizontal = 6.dp, vertical = 4.dp) else Modifier)
}

@Composable
private fun PanelLinea(
    ultimas: Map<String, ConsultaGuardada>,
    apuntadas: List<org.arviko.connect.datos.RecargaApuntada>,
    compras: List<org.arviko.connect.datos.CompraApuntada>,
    enCurso: TipoConsulta?,
    mascota: EstadoMascota?,
    fiesta: Int,
    actualizar: () -> Unit,
    consultarFecha: () -> Unit,
    consultar: (TipoConsulta) -> Unit,
    modifier: Modifier = Modifier,
    verSaldo: () -> Unit = { consultar(TipoConsulta.SALDO) },
    verDetalle: () -> Unit = {},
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

    // Tarjeta héroe: la ÚNICA superficie de color fuerte de Inicio. Destellos pixel muy suaves detrás y confeti al recargar.
    val brillar = remember { !brilloSaldoHecho }
    androidx.compose.runtime.SideEffect { brilloSaldoHecho = true }
    Box(modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(28.dp), ambientColor = Marca.Azul.copy(alpha = 0.5f), spotColor = Marca.Azul.copy(alpha = 0.5f))
        .clip(RoundedCornerShape(28.dp)).then(if (cristalActivo()) Modifier.cristalDeColor(RoundedCornerShape(28.dp),
            listOf(Color(0xFF0A6CFF), Color(0xFF0743B8), MARINO_HERO)) else Modifier.background(HERO)).brilloQueCruza(brillar)) {
        DestellosPixel(Modifier.matchParentSize())
        val compacto = LocalCompacto.current
        val cifra = if (compacto) 32.sp else 40.sp
        val altoCifra = if (compacto) 36.sp else 44.sp
        Column(Modifier.padding(start = if (compacto) 16.dp else 20.dp, end = if (compacto) 4.dp else 8.dp,
            top = if (compacto) 2.dp else 8.dp, bottom = if (compacto) 12.dp else 20.dp)) {
            val contexto = androidx.compose.ui.platform.LocalContext.current
            val umbral = remember { org.arviko.connect.datos.Alertas.umbralCup(contexto) }
            val animo = animoSaldo(saldo?.respuesta, umbral)
            val vSaldo = principalDe(TipoConsulta.SALDO, saldo?.respuesta)?.cantidad
            @Suppress("UNUSED_VARIABLE") val vp = org.arviko.connect.datos.Preferencias.version
            val oculto = org.arviko.connect.datos.Preferencias.ocultarMontos(contexto)
            // Fila de arriba: cuándo se actualizó y el ÚNICO botón de refrescar (pregunta todo en cola).
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    enCurso != null -> "Preguntando a ETECSA…"
                    saldo != null -> "Saldo principal · " + antiguedad(saldo.fechaMs, ahora)
                    else -> "Saldo principal"
                }, style = MaterialTheme.typography.labelLarge, color = BLANCO_70, modifier = Modifier.weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite })
                androidx.compose.material3.IconButton(onClick = { org.arviko.connect.datos.Preferencias.ponerOcultarMontos(contexto, !oculto) },
                    modifier = Modifier.size(48.dp).testTag("ojo")
                        .semantics { contentDescription = if (oculto) "Mostrar cantidades" else "Ocultar cantidades" }.pulsable()) {
                    Icon(if (oculto) Iconos.Oculto else Iconos.Ojo, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                androidx.compose.material3.IconButton(onClick = actualizar, enabled = enCurso == null, modifier = Modifier.size(48.dp)
                    .semantics { contentDescription = "Actualizar saldo, bono y datos" }.pulsable(enCurso == null)) {
                    if (enCurso != null) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Icon(Iconos.Recargar, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            LocalTelefonia.current?.paso?.takeIf { it > 0 }?.let { PasosConsulta(it) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                Column(Modifier.weight(1f).offset(x = (-6).dp).testTag("saldo").tocable(true, etiqueta = "Ver detalle", alTocar = verDetalle)) {
                    when {
                        vSaldo is Cantidad.Dinero -> Row(verticalAlignment = Alignment.Bottom) {
                            if (oculto) Text(org.arviko.connect.datos.MONTO_OCULTO, style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = cifra, lineHeight = altoCifra, color = Color.White), fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.semantics { contentDescription = "Saldo oculto" })
                            else CifraAnimada(cantidadTexto(vSaldo.centimos / 100.0), MaterialTheme.typography.displayMedium.copy(
                                fontSize = cifra, lineHeight = altoCifra, color = Color.White, fontFeatureSettings = CIFRAS), FontWeight.ExtraBold)
                            Text(" ${vSaldo.moneda}", style = MaterialTheme.typography.titleSmall, color = BLANCO_70, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 7.dp))
                        }
                        enCurso != null -> Destello(Modifier.padding(vertical = 4.dp).width(160.dp).height(36.dp), claro = true)
                        // Sin datos: un estado honesto, no un «— CUP» gigante.
                        else -> Column {
                            Text("Toca para consultar tu saldo", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("ARVIKO le pregunta a ETECSA con tu SIM.", style = MaterialTheme.typography.bodySmall, color = BLANCO_70)
                        }
                    }
                    // Bono: una línea secundaria pequeña.
                    val vBono = principalDe(TipoConsulta.BONO, bono?.respuesta)?.cantidad
                    if (vBono != null || bono != null) Text(
                        "Bono " + (if (oculto && vBono is Cantidad.Dinero) "${org.arviko.connect.datos.MONTO_OCULTO} ${vBono.moneda}" else vBono?.texto() ?: "ver aviso") + (venceDe(TipoConsulta.BONO, bono)?.let { " · vence ${FECHA_CORTA.format(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = CIFRAS), color = BLANCO_70,
                        modifier = Modifier.padding(top = 2.dp))
                    fraseAnimo(animo, umbral)?.takeIf { animo == Animo.PREOCUPADO && !oculto }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Marca.Oro)
                    }
                }
                // Los momentos (cargando, éxito, error, celebración) mandan; luego el saludo según la hora y, si no, la cara del último saldo.
                var saludoHora by remember { mutableStateOf<org.arviko.connect.core.designsystem.EstadoMascota?>(null) }
                var vuelta by remember { mutableStateOf(0) }
                androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { vuelta++; onPauseOrDispose { } }
                LaunchedEffect(vuelta) {
                    if (vuelta == 0) return@LaunchedEffect
                    // El brillo de la tarjeta va primero; el saludo espera a que termine para no pisarse.
                    if (vuelta == 1 && brillar) kotlinx.coroutines.delay(650)
                    saludoHora = escenaDeHora(java.time.LocalTime.now().hour)
                    kotlinx.coroutines.delay(3_000); saludoHora = null
                }
                ArvikoTocable(mascota ?: saludoHora ?: caraSaldo(saldo?.respuesta), tamano = if (compacto) 44.dp else 56.dp, reaccionar = mascota == null)
            }
            // Datos, Minutos y SMS: tres cifras compactas con una barra fina.
            androidx.compose.material3.HorizontalDivider(Modifier.padding(top = if (compacto) 8.dp else 16.dp, bottom = if (compacto) 8.dp else 14.dp, end = 12.dp), color = Color.White.copy(alpha = 0.14f))
            val bolsa = remember(ultimas[TipoConsulta.DATOS.name]) { bolsaVigente(ultimas[TipoConsulta.DATOS.name], ahora) }
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(Triple("Datos", TipoConsulta.DATOS, CIAN_HALO), Triple("Minutos", TipoConsulta.VOZ, TURQUESA_ARO),
                    Triple("SMS", TipoConsulta.SMS, Marca.Oro)).forEach { (titulo, tipo, tono) ->
                    val (p, consulta) = recursoDe(tipo, saldo, ultimas[tipo.name])
                    val fr = queda(tipo, p?.cantidad)
                    Column(Modifier.weight(1f).heightIn(min = 48.dp)
                        .tocable(true, relleno = false, etiqueta = "Ver detalle", alTocar = verDetalle)
                        .semantics(mergeDescendants = true) {}) {
                        Text(titulo, style = MaterialTheme.typography.labelMedium, color = BLANCO_70, maxLines = 1)
                        if (p == null && enCurso != null) Destello(Modifier.padding(vertical = 3.dp).width(56.dp).height(18.dp), claro = true)
                        else if (p == null && consulta == null) Text("Sin datos", style = MaterialTheme.typography.labelLarge,
                            color = CIAN_HALO, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize, stepSize = 0.5.sp), modifier = Modifier.padding(vertical = 2.dp))
                        else androidx.compose.foundation.layout.BoxWithConstraints {
                            // Estrecho: letra un punto menor para que «44 h 52 min» no se corte.
                            val estilo = if (maxWidth < 100.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium
                            CifraAnimada(p?.cantidad?.texto() ?: if (tipo == TipoConsulta.DATOS) "0 MB" else "Sin plan", estilo.copy(fontFeatureSettings = CIFRAS, color = Color.White),
                                FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        BarraQueda(fr, if (fr != null && fr < 0.25f) Marca.Oro else tono, Modifier.padding(top = 6.dp))
                        p?.vence?.let { Text("vence ${FECHA_CORTA.format(it)}", style = MaterialTheme.typography.labelSmall, color = BLANCO_70, maxLines = 1) }
                    }
                }
            }
            // En 360 dp no caben cuatro cifras en fila: la bolsa va en su propia línea, debajo de Datos.
            bolsa?.let { BloqueBolsaDiaria(it, Modifier.padding(top = 10.dp, end = 12.dp)) }
            // Los tres de siempre, a la vista sin bajar (Roz, 9 dic 2026): Saldo, Bono y Recarga.
            Row(Modifier.fillMaxWidth().padding(top = if (compacto) 8.dp else 16.dp, end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonLinea("Saldo", Iconos.Saldo, enCurso == null, Modifier.weight(1f), verSaldo)
                BotonLinea("Bono", Iconos.Bono, enCurso == null, Modifier.weight(1f)) { consultar(TipoConsulta.BONO) }
                BotonLinea("Recarga", Iconos.Recargar, enCurso == null, Modifier.weight(1f), consultarFecha)
            }
            // Roz (10 dic 2026): cuándo puedo recargar, junto al saldo y debajo de los tres botones.
            FranjaRecarga(recarga, enCurso == null, consultarFecha, Modifier.padding(top = if (compacto) 8.dp else 10.dp, end = 12.dp))
        }
        ConfetiPixel(fiesta, Modifier.matchParentSize())
    }
}

@Composable
private fun BloqueBolsaDiaria(b: org.arviko.connect.core.parser.BolsaDiaria, modifier: Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f))
        .padding(horizontal = 12.dp, vertical = 8.dp).testTag("bolsa-diaria").semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically) {
        Text("Bolsa Diaria", style = MaterialTheme.typography.labelLarge, color = BLANCO_70, modifier = Modifier.weight(1f))
        Text(Cantidad.Datos(b.bytes).texto(), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), color = Color.White,
            fontWeight = FontWeight.Bold, maxLines = 1)
        val detalle = if (!b.activa) "sin empezar" else b.horas?.let { "$it h" }
        detalle?.let { Text(" · $it", style = MaterialTheme.typography.labelMedium, color = BLANCO_70, maxLines = 1) }
    }
}

@Composable
private fun BotonLinea(texto: String, icono: androidx.compose.ui.graphics.vector.ImageVector, activo: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val toque = remember { MutableInteractionSource() }
    Surface(onClick = alTocar, enabled = activo, interactionSource = toque, shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f), contentColor = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier.heightIn(min = 48.dp).rebote(toque).semantics { contentDescription = "Consultar $texto".lowercase().replaceFirstChar { it.uppercase() } }) {
        // En pantallas estrechas (360 dp) el icono se va para que la palabra quepa entera.
        androidx.compose.foundation.layout.BoxWithConstraints(contentAlignment = Alignment.Center) {
            val estrecho = maxWidth < 104.dp
            Row(Modifier.padding(horizontal = if (estrecho) 4.dp else 8.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                if (!estrecho) Icon(icono, null, modifier = Modifier.size(18.dp).padding(end = 0.dp))
                Text(texto, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize, stepSize = 0.5.sp),
                    modifier = Modifier.padding(start = if (estrecho) 0.dp else 6.dp))
            }
        }
    }
}

/** Barra fina de lo que queda (sin referencia: solo la pista). Se llena al cargar, salvo con «Reducir animaciones». */
@Composable
private fun BarraQueda(fraccion: Float?, tono: Color, modifier: Modifier = Modifier) {
    val quieta = sinAnimaciones()
    val f by androidx.compose.animation.core.animateFloatAsState(fraccion ?: 0f,
        if (quieta) tween(0) else tween(700), label = "barra")
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))) {
        if (fraccion != null) Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(tono))
    }
}

private val MARINO_HERO = Color(0xFF020F4F)
private val CIAN_HALO = Color(0xFF1BFBFD)
private val TURQUESA_ARO = Color(0xFF5EF0E6)
private val BLANCO_70 = Color(0xFFD3DEFF)
/** Degradado de 140° #0A6CFF → #0743B8 → #020F4F (aprox. con un lineal en diagonal). */
private val HERO = Brush.linearGradient(listOf(Color(0xFF0A6CFF), Color(0xFF0743B8), MARINO_HERO),
    start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(900f, 1300f))

/* ---------- Accesos rápidos (rejilla bento) ---------- */

@Composable
private fun AccesosRapidos(abrir: (String) -> Unit,
    irA: (Pestana) -> Unit, editar: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Accesos rápidos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = editar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Editar") }
        }
        // Dos acciones principales, grandes; el resto, una fila compacta de iconos.
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaAcceso(Acceso("Transferir saldo", "A otro número Cubacel", Iconos.Transferir, AZUL_BOTON) { abrir("transferir") },
                Modifier.weight(1f).fillMaxHeight())
            TarjetaAcceso(Acceso("Recargar", "Con el código de la tarjeta", Iconos.Recargar, AZUL_BOTON) { abrir("recargar") },
                Modifier.weight(1f).fillMaxHeight())
        }
        Surface(shape = RoundedCornerShape(20.dp), color = c.surfaceContainer,
            border = bordeTarjeta(), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(vertical = 8.dp)) {
                listOf(Acceso("Planes", "", Iconos.Comprar, c.onSurface) { irA(Pestana.COMPRAR) },
                    Acceso("Nauta", "", Iconos.Wifi, c.onSurface) { irA(Pestana.NAUTA) },
                    Acceso("Llamadas", "", Iconos.Llamar, c.onSurface) { abrir("llamadas") },
                    Acceso("Adelanto", "", Iconos.Saldo, c.onSurface) { abrir("adelanto") },
                    Acceso("Pedir saldo", "", Iconos.Mensaje, c.onSurface) { abrir("pedir") }).forEach { a ->
                    AccesoCompacto(a, Modifier.weight(1f))
                }
            }
        }
    }
}

private class Acceso(val titulo: String, val detalle: String, val icono: ImageVector, val tono: Color, val accion: () -> Unit)

@Composable
private fun CIAN_ACCESO(c: androidx.compose.material3.ColorScheme) = if (c.background.luminance() < 0.2f) CIAN_HALO else Color(0xFF0A5BD6)

@Composable
private fun AccesoCompacto(a: Acceso, modifier: Modifier) {
    val toque = remember { MutableInteractionSource() }
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(interactionSource = toque, indication = androidx.compose.material3.ripple(),
        role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Abrir", onClick = a.accion).padding(vertical = 8.dp).heightIn(min = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(a.icono, null, tint = if (esNegroPuro()) MaterialTheme.colorScheme.secondary else a.tono, modifier = Modifier.size(24.dp))
        // Una palabra por línea y sin cortar palabras: si no cabe, la letra se achica (con letra muy grande salía «Pedir saldc»).
        Text(a.titulo.replace(' ', '\n'), style = MaterialTheme.typography.labelMedium, maxLines = 2, softWrap = false,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize, stepSize = 0.5.sp))
    }
}

@Composable
private fun TarjetaAcceso(a: Acceso, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val toque = remember { MutableInteractionSource() }
    Surface(onClick = a.accion, interactionSource = toque, shape = RoundedCornerShape(20.dp), color = c.surfaceContainer,
        border = bordeTarjeta(), modifier = modifier.heightIn(min = 104.dp).rebote(toque)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (esNegroPuro()) CajaIcono(a.icono, a.tono, 40.dp)
            else Box(Modifier.size(40.dp).background(a.tono, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(a.icono, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(a.titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(a.detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FranjaRecarga(estado: EstadoRecarga?, activo: Boolean, consultar: () -> Unit, modifier: Modifier = Modifier) {
    val (texto, tono) = textoFranjaRecarga(estado, LocalDate.now())
    Row(modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(MARINO_HERO.copy(alpha = 0.35f))
        .clickable(enabled = activo, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Consultar fecha de recarga", onClick = consultar)
        .semantics(mergeDescendants = true) {}.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Iconos.Recargar, null, tint = tono, modifier = Modifier.size(18.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = CIFRAS), color = Color.White,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp).testTag("franja-recarga"))
    }
}

internal fun textoFranjaRecarga(estado: EstadoRecarga?, hoy: LocalDate): Pair<String, Color> = when (estado) {
    is EstadoRecarga.Bloqueada -> textosRecarga(estado, hoy).let { (a, b) ->
        listOfNotNull(a, b).joinToString(" · ") + (if (estado.estimado) " (estimado)" else "") to Marca.Oro }
    is EstadoRecarga.Disponible -> textosRecarga(estado, hoy).let { (a, b) ->
        listOfNotNull(a, b).joinToString(" · ") + (if (estado.estimado) " (estimado)" else "") to CIAN_HALO }
    else -> "¿Cuándo puedo recargar? Toca para saberlo" to CIAN_HALO
}

/**
 * Adelanta Saldo: eliges 25 o 50, lees el aviso, confirmas en ARVIKO y se abre la ventana de ETECSA.
 * Ni costo ni resultado inventados: los dice ETECSA.
 */
@Composable
internal fun HojaAdelanto(sim: String, pedir: (Int) -> String?) {
    val c = MaterialTheme.colorScheme
    var cup by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmar by remember { mutableStateOf(false) }
    var hecho by rememberSaveable { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    TituloHoja("Adelanta Saldo", Iconos.Saldo)
    val enviado = hecho
    if (enviado != null) {
        Surface(color = c.primaryContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Mira la ventana de ETECSA", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = c.onPrimaryContainer)
                Text("Escribe $enviado y pulsa ENVIAR. ETECSA te dirá si te dio el adelanto.", style = MaterialTheme.typography.bodyMedium,
                    color = c.onPrimaryContainer)
            }
        }
        return
    }
    Text("ETECSA te presta saldo ahora y lo descuenta de tu próxima recarga. El costo lo indica ETECSA.",
        style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ADELANTO_CANTIDADES.forEach { n ->
            val si = cup == n
            Surface(shape = RoundedCornerShape(18.dp), color = if (si) Marca.AzulClaro.copy(alpha = 0.16f) else c.surfaceContainerHigh,
                border = if (si) androidx.compose.foundation.BorderStroke(2.dp, acentoElegido()) else bordeTarjeta(),
                modifier = Modifier.weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(18.dp))
                    .selectable(si, role = androidx.compose.ui.semantics.Role.RadioButton) { cup = n; error = null }) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$n", style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.ExtraBold)
                    Text("CUP", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                }
            }
        }
    }
    Text("Se pide con $sim.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    error?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodyMedium) }
    BotonPrincipal(onClick = { confirmar = true }, enabled = cup != null, shape = CircleShape,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(cup?.let { "Pedir adelanto de $it CUP" } ?: "Elige 25 o 50 CUP", fontWeight = FontWeight.Bold)
    }
    val elegido = cup
    if (confirmar && elegido != null) AlertDialog(onDismissRequest = { confirmar = false },
        title = { Text("¿Pedir $elegido CUP de adelanto?") },
        text = { Text("ETECSA lo descontará de tu próxima recarga. Se abre su ventana: allí escribes $elegido y pulsas ENVIAR.") },
        confirmButton = { TextButton(onClick = {
            confirmar = false
            val no = pedir(elegido)
            if (no == null) hecho = elegido else error = no
        }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Sí, pedir") } },
        dismissButton = { TextButton(onClick = { confirmar = false }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
}

/** Hoja inferior compacta de Inicio. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HojaInicio(alCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = alCerrar,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) { contenido() }
    }
}

@Composable
private fun TituloHoja(titulo: String, icono: ImageVector, etiqueta: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
        CajaIcono(icono, MaterialTheme.colorScheme.primary, 40.dp)
        Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp).semantics { heading() })
        etiqueta?.let { Box(Modifier.padding(start = 8.dp)) { Etiqueta(it, ConnectTheme.estado.avisoFondo, ConnectTheme.estado.aviso) } }
    }
}


private var brilloSaldoHecho = false

/**
 * Detalle de la línea: todo lo último que se sabe, sin preguntar a ETECSA. Solo el botón de actualizar
 * consulta (decisión de Roz, 17 dic 2026). Se abre creciendo desde arriba, donde está la tarjeta.
 */
@Composable
private fun DetalleLinea(ultimas: Map<String, ConsultaGuardada>, enCurso: TipoConsulta?, actualizar: () -> Unit, alCerrar: () -> Unit) {
    val quieta = sinAnimaciones()
    val entrada = remember { androidx.compose.animation.core.Animatable(if (quieta) 1f else 0f) }
    LaunchedEffect(Unit) { if (!quieta) entrada.animateTo(1f, tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val ahora = System.currentTimeMillis()
    val saldo = ultimas[TipoConsulta.SALDO.name]
    val bono = ultimas[TipoConsulta.BONO.name]
    val oculto = org.arviko.connect.datos.Preferencias.ocultarMontos(LocalContext.current)
    androidx.compose.ui.window.Dialog(onDismissRequest = alCerrar,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().graphicsLayer {
            alpha = entrada.value
            val e = 0.9f + 0.1f * entrada.value
            scaleX = e; scaleY = e
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.15f)
        }) {
            Column(Modifier.fillMaxSize().then(Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.systemBars)).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = alCerrar, modifier = Modifier.pulsable()) { Icon(Iconos.Atras, "Volver") }
                    Text("Tu línea", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).semantics { heading() })
                    androidx.compose.material3.IconButton(onClick = actualizar, enabled = enCurso == null,
                        modifier = Modifier.semantics { contentDescription = "Actualizar saldo, bono y datos" }.pulsable(enCurso == null)) {
                        if (enCurso != null) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Iconos.Recargar, null)
                    }
                }
                Text("Lo último que te dijo ETECSA. Para preguntar de nuevo, toca actualizar.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val vSaldo = principalDe(TipoConsulta.SALDO, saldo?.respuesta)?.cantidad
                val vBono = principalDe(TipoConsulta.BONO, bono?.respuesta)?.cantidad
                val filas = mutableListOf<@Composable (Modifier) -> Unit>()
                filas += { m -> Indicador("Saldo", vSaldo, saldo, ahora, venceDe(TipoConsulta.SALDO, saldo), m, cargando = enCurso != null, oculto = oculto) }
                filas += { m -> Indicador("Bono", vBono, bono, ahora, venceDe(TipoConsulta.BONO, bono), m, oculto = oculto) }
                listOf("Datos" to TipoConsulta.DATOS, "Minutos" to TipoConsulta.VOZ, "SMS" to TipoConsulta.SMS).forEach { (titulo, tipo) ->
                    filas += { m ->
                        val (p, consulta) = recursoDe(tipo, saldo, ultimas[tipo.name])
                        Indicador(titulo, p?.cantidad, consulta ?: saldo.takeIf { p != null }, ahora, p?.vence, m)
                    }
                }
                bolsaVigente(ultimas[TipoConsulta.DATOS.name], ahora)?.let { b -> filas += { m ->
                    Indicador("Bolsa Diaria", Cantidad.Datos(b.bytes), ultimas[TipoConsulta.DATOS.name], ahora, null, m)
                } }
                filas.forEachIndexed { i, fila ->
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = bordeTarjeta(),
                        modifier = Modifier.fillMaxWidth().aparecer(i)) { fila(Modifier.padding(16.dp)) }
                }
            }
        }
    }
}

private fun venceDe(tipo: TipoConsulta, c: ConsultaGuardada?): LocalDate? = principalDe(tipo, c?.respuesta, c?.fechaMs)?.vence

@Composable
private fun Indicador(titulo: String, valor: Cantidad?, consulta: ConsultaGuardada?, ahora: Long, vence: LocalDate?, modifier: Modifier,
    queda: Float? = null, cargando: Boolean = false, oculto: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        when {
            oculto && valor is Cantidad.Dinero -> Text("${org.arviko.connect.datos.MONTO_OCULTO} ${valor.moneda}", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, modifier = Modifier.semantics { contentDescription = "Cantidad oculta" })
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
        Text(consulta?.let { "Actualizado " + antiguedad(it.fechaMs, ahora) } ?: if (cargando) "Preguntando a ETECSA…" else "Sin consultar",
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
    // Se relee al anotar o quitar un número.
    var version by remember { mutableIntStateOf(0) }
    fun tipoDe(p: String) = if (p == "*99") UltimosNumeros.Tipo.COBRO_REVERTIDO else UltimosNumeros.Tipo.OCULTO
    fun llamarA(p: String, n: String) { UltimosNumeros.anotar(contexto, tipoDe(p), n); version++; llamar(p + n) }
    val elegir = rememberElegirContacto { k ->
        if (k == null) return@rememberElegirContacto // cancelado: no se hace nada
        val n = numeroParaLlamar(k.numero)
        if (n == null) android.widget.Toast.makeText(contexto, "Ese contacto no tiene un número que se pueda usar.", android.widget.Toast.LENGTH_LONG).show()
        else llamarA(prefijo, n)
    }
    Column {
        FilaLlamada("Llamar", "Abre el teléfono para marcar", Iconos.Llamar) {
            org.arviko.connect.telefonia.abrirSeguro(contexto, android.content.Intent(android.content.Intent.ACTION_DIAL),
                "Este teléfono no tiene marcador.")
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FilaLlamada("Llamar a cobro revertido (*99)", "Paga quien recibe la llamada. Elige el contacto", Iconos.Asterisco) { prefijo = "*99"; elegir() }
        UltimosChips(remember(version) { UltimosNumeros.lista(contexto, UltimosNumeros.Tipo.COBRO_REVERTIDO) }, "*99",
            { llamarA("*99", it) }, { UltimosNumeros.quitar(contexto, UltimosNumeros.Tipo.COBRO_REVERTIDO, it); version++ })
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FilaLlamada("Llamar con número oculto (#31#)", "No ven tu número. Elige el contacto", Iconos.Oculto) { prefijo = "#31#"; elegir() }
        UltimosChips(remember(version) { UltimosNumeros.lista(contexto, UltimosNumeros.Tipo.OCULTO) }, "#31#",
            { llamarA("#31#", it) }, { UltimosNumeros.quitar(contexto, UltimosNumeros.Tipo.OCULTO, it); version++ })
    }
}

/** Últimos números usados: tocar llama otra vez; mantener pulsado lo quita de la lista. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun UltimosChips(numeros: List<String>, prefijo: String, usar: (String) -> Unit, quitar: (String) -> Unit) {
    if (numeros.isEmpty()) return
    var quitando by remember { mutableStateOf<String?>(null) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        numeros.forEach { n ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = bordeTarjeta(),
                modifier = Modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .combinedClickable(onClickLabel = if (prefijo == "transferencia") "Usar este número" else "Llamar", onLongClickLabel = "Quitar de la lista", onLongClick = { quitando = n }) { usar(n) }) {
                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    Text(numeroOculto(n), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = CIFRAS),
                        modifier = Modifier.semantics { contentDescription = (if (prefijo == "transferencia") "Número" else "Llamar con $prefijo al número") + " que termina en ${n.takeLast(2)}" })
                }
            }
        }
    }
    quitando?.let { n ->
        AlertDialog(onDismissRequest = { quitando = null }, title = { Text("¿Quitar ${numeroOculto(n)}?") },
            text = { Text("Solo se quita de esta lista de ARVIKO.") },
            confirmButton = { TextButton(onClick = { quitar(n); quitando = null }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Quitar") } },
            dismissButton = { TextButton(onClick = { quitando = null }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
    }
}

private fun avisarSiHay(c: android.content.Context, aviso: String?) {
    if (aviso != null) android.widget.Toast.makeText(c, aviso, android.widget.Toast.LENGTH_LONG).show()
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
private fun RecargaYTransferencia(parte: String, simTexto: String, abrirMenuTransferir: () -> Unit, abrirMenuRecarga: () -> Unit,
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
    var verCodigo by remember { mutableStateOf(false) }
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
      if (parte == "transferir") {
        TituloHoja("Transferir saldo", Iconos.Transferir)
        if (frecuentes.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                frecuentes.forEach { d ->
                    FilterChip(selected = numeroCubacel(numero) == d.numero, onClick = { numero = d.numero; alias = d.alias },
                        label = { Text(d.alias.ifBlank { numeroOculto(d.numero) }) }, modifier = Modifier.heightIn(min = 48.dp).pulsable())
                }
                TextButton(onClick = { gestionando = true }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Editar") }
            }
        }
        // Últimos números a los que transferiste (además de los frecuentes con nombre).
        var versionUltimos by remember { mutableIntStateOf(0) }
        val ultimos = remember(versionUltimos, frecuentes) {
            UltimosNumeros.lista(contexto, UltimosNumeros.Tipo.TRANSFERENCIA).filter { n -> frecuentes.none { it.numero == n } }
        }
        if (ultimos.isNotEmpty()) {
            Text("Últimos", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
            UltimosChips(ultimos, "transferencia", { numero = it },
                { UltimosNumeros.quitar(contexto, UltimosNumeros.Tipo.TRANSFERENCIA, it); versionUltimos++ })
        }
        // Compacto: destinatario en una fila; monto y PIN lado a lado; un solo botón.
        OutlinedTextField(numero, { numero = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(16) },
            label = { Text("Número Cubacel") }, singleLine = true, isError = numero.isNotBlank() && destino == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
            trailingIcon = { TextButton(onClick = elegir, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Contactos") } })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(monto, { monto = it.filter(Char::isDigit).trimStart('0').take(6) }, label = { Text("Monto CUP") }, singleLine = true,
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
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "$m CUP" }.pulsable())
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(guardarFrecuente, role = Role.Switch) { guardarFrecuente = it }) {
            Text("Guardar en frecuentes", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(guardarFrecuente, onCheckedChange = null)
        }
        if (guardarFrecuente) OutlinedTextField(alias, { alias = it.take(30) }, label = { Text("Nombre (opcional)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        val enviando = telefonia?.transfiriendo == true
        BotonConEspera(if (enviando) EstadoEspera.ESPERANDO else EstadoEspera.REPOSO, onClick = { resumen = "transferir" },
            enabled = destino != null && cup != null && pin.length in 4..8 && !enviando, modifier = Modifier.fillMaxWidth(),
            descripcionEspera = "Transfiriendo") {
            Text(cup?.let { "Transferir $it CUP" } ?: "Transferir")
        }
        var cambiandoClave by remember { mutableStateOf(false) }
        TextButton(onClick = { cambiandoClave = true }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cambiar clave de transferencia") }
        if (cambiandoClave) DialogoCambiarClave({ cambiandoClave = false }) { vieja, nueva ->
            cambiandoClave = false
            if (telefonia?.cambiarClave(vieja, nueva) != true)
                android.widget.Toast.makeText(contexto, "Revisa las claves (4 a 8 cifras), o espera un minuto si acabas de hacer otra operación.", android.widget.Toast.LENGTH_LONG).show()
        }

      } else {
        // Recarga con tarjeta.
        TituloHoja("Recargar", Iconos.Recargar, etiqueta = "En prueba")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            run {
                Text("Aún no se ha comprobado con tarjetas reales. Si algo sale raro, cuéntanoslo desde Ajustes.",
                    style = MaterialTheme.typography.bodySmall, color = ConnectTheme.estado.aviso)
                Text("Con el código de la tarjeta. Solo se usa para esta recarga: no se guarda.", style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(codigo, { codigo = it.filter(Char::isDigit).take(20) }, label = { Text("Código") }, singleLine = true,
                        visualTransformation = if (verCodigo) EnBloques else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        trailingIcon = { androidx.compose.material3.IconButton(onClick = { verCodigo = !verCodigo }, modifier = Modifier.pulsable()) {
                            Icon(if (verCodigo) Iconos.Oculto else Iconos.Ojo, if (verCodigo) "Ocultar código" else "Ver código")
                        } },
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Código de la tarjeta" })
                    val toque2 = remember { MutableInteractionSource() }
                    BotonPrincipal(onClick = { resumen = "recargar" }, enabled = codigo.length >= 10, interactionSource = toque2,
                        modifier = Modifier.heightIn(min = 56.dp).rebote(toque2)) { Text("Recargar") }
                }
                TextButton(onClick = {
                    val pegado = codigoDelPortapapeles(contexto)
                    if (pegado != null) { codigo = pegado; verCodigo = true }
                    else android.widget.Toast.makeText(contexto, "No hay un código de recarga copiado.", android.widget.Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.heightIn(min = 48.dp).testTag("pegar-codigo").pulsable()) { Text("Pegar código") }
                TextButton(onClick = { anotando = true }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Anotar una recarga que ya hice") }
            }
        }
      }
    }

    telefonia?.resultadoTransferencia?.let { r ->
        var formato by remember(r) { mutableStateOf<Tarjeta?>(null) }
        val vistaR = androidx.compose.ui.platform.LocalView.current
        LaunchedEffect(r) { vibrar(vistaR, r.exito) }
        AlertDialog(onDismissRequest = { telefonia.cerrarTransferencia() },
            title = { Row(verticalAlignment = Alignment.CenterVertically) {
                if (r.exito) PalomitaDibujada(Modifier.padding(end = 8.dp), tamano = 26.dp, descripcion = null)
                Text(r.titulo)
            } },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                r.detalle?.let { Text(it) }
                if (!r.exito && r.respuesta.isNotBlank()) Text("«${r.respuesta}»", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                if (r.comprobante != null) {
                    Text("¿Cómo quieres compartirlo?", style = MaterialTheme.typography.labelLarge)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null to "Comprobante", Tarjeta.REGALO to "Regalo", Tarjeta.CUMPLE to "Cumpleaños").forEach { (t, nombre) ->
                            androidx.compose.material3.FilterChip(selected = formato == t, onClick = { formato = t }, label = { Text(nombre) },
                                modifier = Modifier.testTag("formato-$nombre").pulsable())
                        }
                    }
                }
            } },
            confirmButton = { TextButton(onClick = { telefonia.cerrarTransferencia() }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Entendido") } },
            dismissButton = { val comp = r.comprobante
                if (comp != null) {
                val traje = org.arviko.connect.core.designsystem.LocalTraje.current
                TextButton(onClick = {
                    alcance.launch {
                        val elegido = formato
                        val envio = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                if (elegido == null) compartirComprobante(contexto, comp, traje) else compartirTarjeta(contexto, elegido, traje, comp.montoCentimos)
                            }.getOrNull()
                        }
                        if (envio == null) android.widget.Toast.makeText(contexto, "No se pudo preparar la imagen. Libera espacio y prueba otra vez.",
                            android.widget.Toast.LENGTH_LONG).show()
                        else {
                            org.arviko.connect.telefonia.abrirSeguro(contexto, envio, "No hay ninguna app para compartir.")
                            org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.MENSAJERO)
                        }
                    }
                }, modifier = Modifier.heightIn(min = 48.dp).testTag("compartir-comprobante").pulsable()) { Text("Compartir") }
            } else if (telefonia.hayPlanB) TextButton(onClick = { telefonia.transferenciaAlMarcador() },
                modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("No salió: usar el marcador") } })
    }
    when (resumen) {
        "transferir" -> if (destino != null && cup != null) HojaResumen(
            titulo = "Revisa la transferencia",
            lineas = listOf("Vas a transferir $cup CUP a ${numeroOculto(destino)}", "Desde $simTexto"),
            grande = "$cup CUP", deslizar = true,
            nota = "Se abre la ventana de ETECSA con la transferencia; allí ves si se hizo. El PIN no se guarda." +
                if (!TRANSFERENCIA_VERIFICADA) " Es una función nueva: si ETECSA contesta algo raro, cuéntanoslo." else "",
            confirmar = "Transferir $cup CUP ahora",
            alCerrar = { resumen = null },
            extra = if (guardarFrecuente) {
                { Text("Se guardará en frecuentes" + alias.trim().let { if (it.isNotEmpty()) " como «$it»" else "" } + ".",
                    style = MaterialTheme.typography.bodySmall, color = c.secondary) }
            } else null,
        ) { conVerificacion(contexto, cup * 100L, "Confirma la transferencia de $cup CUP") {
            if (guardarFrecuente) alcance.launch { agenda.anotar(destino, alias) }
            val clave = pin.toCharArray(); pin = ""; resumen = null
            val no = telefonia?.transferir(destino, cup, clave) ?: "La línea no está lista. Prueba otra vez."
            if (no == null) UltimosNumeros.anotar(contexto, UltimosNumeros.Tipo.TRANSFERENCIA, destino)
            if (no != null) android.widget.Toast.makeText(contexto, no, android.widget.Toast.LENGTH_LONG).show()
        } }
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
                        TextButton(onClick = { alcance.launch { agenda.borrar(d.numero) } }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Quitar") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { gestionando = false }, modifier = Modifier.pulsable()) { Text("Listo") } })
}

/** Solo se lee al tocar «Pegar código»: nunca en segundo plano. */
internal fun codigoDelPortapapeles(c: android.content.Context): String? {
    val cm = c.getSystemService(android.content.ClipboardManager::class.java) ?: return null
    val texto = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(c)?.toString() ?: return null
    return codigoRecarga(texto)
}

internal fun codigoRecarga(texto: String): String? = texto.filter(Char::isDigit).takeIf { it.length in 10..20 }

internal fun enBloques(codigo: String) = codigo.chunked(4).joinToString(" ")

private object EnBloques : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val fuera = enBloques(text.text)
        val mapa = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int) = (offset + offset / 4 - if (offset > 0 && offset % 4 == 0) 1 else 0).coerceIn(0, fuera.length)
            override fun transformedToOriginal(offset: Int) = (offset - offset / 5).coerceIn(0, text.length)
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(fuera), mapa)
    }
}

@Composable
private fun HojaResumen(titulo: String, lineas: List<String>, nota: String, confirmar: String, alCerrar: () -> Unit,
    extra: (@Composable () -> Unit)? = null, grande: String? = null, deslizar: Boolean = false, alConfirmar: () -> Unit) {
    AlertDialog(onDismissRequest = alCerrar,
        icon = { Mascota(EstadoMascota.CARGANDO, tamano = 56.dp) },
        title = { Text(titulo) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                grande?.let {
                    Text(it, style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.fillMaxWidth().testTag("resumen-grande"), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                lineas.forEachIndexed { i, l ->
                    Text(l, style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (i == 0) FontWeight.SemiBold else null)
                }
                Text(nota, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                extra?.invoke()
                if (deslizar) ConfirmarDeslizando(confirmar, alConfirmar, Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { if (!deslizar) BotonPrincipal(onClick = alConfirmar, modifier = Modifier.heightIn(min = 48.dp)) { Text(confirmar) } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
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
        confirmButton = { BotonPrincipal(onClick = { if (dia != null && cup != null) alGuardar(dia, cup) }, enabled = dia != null && cup != null) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.pulsable()) { Text("Cancelar") } })
}

/* ---------- Nauta ---------- */

/** Solo si hay una sesión apuntada con el contador; si no, nada. */
@Composable
private fun TarjetaNauta(abrir: () -> Unit, modifier: Modifier = Modifier) {
    val s = rememberSesionDirecta()
    val alcance = rememberCoroutineScope()
    val inicio = s.inicio ?: return
    val directa = s.id != null
    Bloque(if (directa) "Tienes Nauta conectada" else "Contador de Nauta en marcha", Iconos.Wifi, modifier.testTag("tarjeta-nauta")) {
        Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
            Text((s.cuenta?.let { "$it · " } ?: "") + "empezó ${antiguedad(inicio, System.currentTimeMillis())}.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (directa) BotonPrincipal(onClick = { s.cerrar(alcance) }, enabled = !s.trabajando,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (s.trabajando) "Cerrando…" else "Cerrar sesión") }
            else OutlinedButton(onClick = { ContadorSesion.terminar(s.contexto); s.refrescar() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).pulsable()) { Text("Ya cerré la sesión") }
            TextButton(onClick = abrir, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Ver en Nauta") }
        }
    }
    DialogoCierre(s, alcance)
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
        confirmButton = { BotonPrincipal(onClick = {
            val a = vieja.toCharArray(); val b = nueva.toCharArray(); vieja = ""; nueva = ""; alCambiar(a, b)
        }, enabled = bien(vieja) && bien(nueva) && vieja != nueva, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cambiar") } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
}

/** «Buenos días», «Buenas tardes» o «Buenas noches» según la hora. */
internal fun saludo(hora: Int) = when (hora) {
    in 5..11 -> "Buenos días"
    in 12..19 -> "Buenas tardes"
    else -> "Buenas noches"
}

/** Hueco que brilla suave mientras llega la respuesta (quieto con «Reducir animaciones»). */
@Composable
internal fun Destello(modifier: Modifier = Modifier, claro: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val quieta = sinAnimaciones()
    val a = if (quieta) 0.5f else androidx.compose.animation.core.rememberInfiniteTransition(label = "destello").animateFloat(0.25f, 0.6f,
        androidx.compose.animation.core.infiniteRepeatable(tween(800), androidx.compose.animation.core.RepeatMode.Reverse), label = "a").value
    Box(modifier.graphicsLayer { alpha = a }.background((if (claro) Color.White else c.onSurfaceVariant).copy(alpha = 0.35f), RoundedCornerShape(8.dp))
        .semantics { contentDescription = "Cargando" })
}

/** Aro de lo que queda: color de la marca (ámbar si queda poco); gris si no hay con qué comparar. */
@Composable
private fun AroQueda(fraccion: Float?, conValor: Boolean, icono: ImageVector, tono: Color, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val quieta = sinAnimaciones()
    val f by androidx.compose.animation.core.animateFloatAsState(fraccion ?: if (conValor) 1f else 0f,
        if (quieta) androidx.compose.animation.core.snap() else tween(700), label = "aro")
    val color = when {
        fraccion == null -> Color.White.copy(alpha = 0.55f)
        fraccion < 0.25f -> Marca.Oro
        else -> tono
    }
    Box(modifier.size(52.dp).semantics { fraccion?.let { stateDescription = "Queda el ${(it * 100).toInt()} %" } }, contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator(progress = { f }, modifier = Modifier.fillMaxSize(), color = color,
            trackColor = Color.White.copy(alpha = 0.16f), strokeWidth = 5.dp, gapSize = 0.dp)
        androidx.compose.material3.Icon(icono, null, tint = color, modifier = Modifier.size(20.dp))
    }
}
