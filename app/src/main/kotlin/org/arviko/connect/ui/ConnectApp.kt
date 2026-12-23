package org.arviko.connect.ui

import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota

/** Una notificación de ARVIKO que abre una pestaña concreta. Solo cambia de pestaña: nunca consulta ni entra a Nauta. */
object IrAPestana {
    const val EXTRA = "org.arviko.connect.PESTANA"
    var pendiente by mutableStateOf<Pestana?>(null)

    fun recibir(i: android.content.Intent?) {
        val nombre = i?.getStringExtra(EXTRA) ?: return
        pendiente = Pestana.entries.firstOrNull { it.name == nombre }
        i.removeExtra(EXTRA)
    }

    fun intent(c: android.content.Context, p: Pestana) = android.content.Intent(c, org.arviko.connect.MainActivity::class.java)
        .setAction("org.arviko.connect.ABRIR_" + p.name).putExtra(EXTRA, p.name)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

enum class Pestana(val titulo: String, val icono: ImageVector) {
    INICIO("Inicio", Iconos.Inicio),
    COMPRAR("Comprar", Iconos.Comprar),
    NAUTA("Nauta", Iconos.Wifi),
    MAS("Más", Iconos.Mas),
}

/**
 * Raíz de la app: tema, cabecera, contenido de la pestaña y la barra inferior pegada al borde.
 * Pantalla completa (edge-to-edge): el contenido pasa por debajo de las barras de Android y se
 * aparta con sus márgenes.
 */
@Composable
fun ConnectApp(pestanaInicial: Pestana = Pestana.INICIO, aparienciaInicial: AjustesApariencia = AjustesApariencia(), primerArranque: Boolean = false,
    bloqueo: org.arviko.connect.datos.Bloqueo? = null, pedirHuella: () -> (() -> Unit)? = { null }, gamaBaja: Boolean = false) {
    var pestana by rememberSaveable { mutableStateOf(pestanaInicial) }
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var apariencia by rememberSaveable(stateSaver = GuardadoApariencia) { mutableStateOf(aparienciaInicial) }
    var verPermisos by rememberSaveable { mutableStateOf(primerArranque) }
    // Un atajo del icono lleva a Inicio, que lo atiende.
    androidx.compose.runtime.LaunchedEffect(Favoritos.pendiente) { if (Favoritos.pendiente != null) pestana = Pestana.INICIO }
    androidx.compose.runtime.LaunchedEffect(IrAPestana.pendiente) { IrAPestana.pendiente?.let { pestana = it; IrAPestana.pendiente = null } }
    val versionTraje = org.arviko.connect.datos.Trajes.version
    val dia = java.time.LocalDate.now()
    val traje = androidx.compose.runtime.remember(versionTraje, dia) { org.arviko.connect.datos.Trajes.actual(contexto) }
    // Cambio de tema al instante. El fundido de la 1.3.0 se quitó en la 1.3.2: su «foto» guardaba solo el fondo viejo
    // (las tarjetas se redibujaban con el tema nuevo) y la animación se cancelaba sola, así que la pantalla se quedaba a medias.
    val cambiarApariencia: (AjustesApariencia) -> Unit = { nueva ->
        AparienciaGuardada.guardar(contexto, nueva)
        apariencia = nueva
    }
    androidx.compose.runtime.CompositionLocalProvider(org.arviko.connect.core.designsystem.LocalGamaBaja provides gamaBaja,
        org.arviko.connect.core.designsystem.LocalTraje provides traje) {
    ConnectTheme(apariencia) {
        val fuenteCristal = rememberFuenteCristal()
        androidx.compose.runtime.CompositionLocalProvider(LocalFuenteCristal provides if (apariencia.cristal) fuenteCristal else null) {
        BarrasDelSistema()
        if (bloqueo?.bloqueada == true) PantallaBloqueo(bloqueo, pedirHuella()) else if (verPermisos) PantallaPermisos { verPermisos = false } else ConTelefonia {
        org.arviko.connect.nauta.VigilanteReconexion()
        val menu = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
        val alcance = androidx.compose.runtime.rememberCoroutineScope()
        val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
        var seccion by rememberSaveable { mutableStateOf<SeccionMenu?>(null) }
        var apartado by rememberSaveable { mutableStateOf<String?>(null) }
        var buscando by rememberSaveable { mutableStateOf(false) }
        val apartadoVisible = apartado.takeIf { pestana == Pestana.MAS && seccion == null }
        val moverMenu = { abrir: Boolean ->
            val destino = if (abrir) androidx.compose.material3.DrawerValue.Open else androidx.compose.material3.DrawerValue.Closed
            alcance.launch { if (quieta) menu.snapTo(destino) else if (abrir) menu.open() else menu.close() }; Unit
        }
        androidx.activity.compose.BackHandler(menu.isOpen) { moverMenu(false) }
        androidx.activity.compose.BackHandler(!menu.isOpen && seccion != null) { seccion = null }
        androidx.activity.compose.BackHandler(!menu.isOpen && apartadoVisible != null) { apartado = null }
        // Con el menú cerrado, el arrastre solo nace en BordeMenu: si no, choca con el gesto «atrás» y con las listas horizontales.
        androidx.compose.material3.ModalNavigationDrawer(drawerState = menu, gesturesEnabled = menu.isOpen || menu.isAnimationRunning,
            drawerContent = { ContenidoMenu(pestana, seccion, { pestana = it; seccion = null; moverMenu(false) }, { seccion = it; moverMenu(false) }, menu.targetValue == androidx.compose.material3.DrawerValue.Open) }) {
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = { BarraInferior(if (seccion == null) pestana else null) { pestana = it; seccion = null; apartado = null } },
        ) { relleno ->
            val e = ConnectTheme.espaciado
            // El fondo va dentro de la fuente: sin él la capa desenfocada es transparente a trozos y se lee el texto nítido de debajo.
            val cielo = pestana == Pestana.INICIO && seccion == null
            Box(Modifier.fillMaxSize().then(if (cielo) Modifier.background(MaterialTheme.colorScheme.background).estrellasDeFondo(MaterialTheme.colorScheme.background.luminance() < 0.2f, WindowInsets.statusBars.getTop(androidx.compose.ui.platform.LocalDensity.current).toFloat(), with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }) else Modifier).then(if (apariencia.cristal) Modifier.comoFuenteDeCristal(fuenteCristal).background(MaterialTheme.colorScheme.background) else Modifier)) {
            Column(Modifier.fillMaxSize().halo(org.arviko.connect.core.designsystem.esNegroPuro()).statusBarsPadding().sinBotonesDeAndroidALosLados()) {
                BarraSuperior(pestana, seccion?.titulo ?: apartadoVisible, { moverMenu(true) }, { if (seccion != null) seccion = null else apartado = null }) {
                                        if (pestana == Pestana.MAS) androidx.compose.material3.IconButton(onClick = { buscando = !buscando }, modifier = Modifier.pulsable()) {
                        Icon(Iconos.Buscar, contentDescription = "Buscar un ajuste", modifier = Modifier.size(22.dp))
                    }
                }
                val margen = Modifier.fillMaxSize()
                val interior = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = relleno.calculateBottomPadding() + e.l)
                AnimatedContent(seccion?.name ?: listOfNotNull(pestana.name, apartadoVisible).joinToString("/"), Modifier.weight(1f), label = "pestaña", transitionSpec = {
                    if (quieta) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(tween(200, delayMillis = 60)) + slideInVertically(tween(260)) { it / 40 }) togetherWith fadeOut(tween(90))
                }) { clave ->
                    val s = SeccionMenu.entries.firstOrNull { it.name == clave }
                    if (s != null) PaginaSeccion(s, margen.verticalScroll(rememberScrollState()).padding(interior))
                    else when (Pestana.valueOf(clave.substringBefore('/'))) {
                        Pestana.INICIO -> PantallaInicio({ pestana = it }, margen.verticalScroll(rememberScrollState()).abrirMenuDeslizando { moverMenu(true) }.padding(interior))
                        Pestana.COMPRAR -> PantallaComprar(interior, margen)
                        Pestana.MAS -> PantallaAjustes(apariencia, cambiarApariencia, margen.verticalScroll(rememberScrollState()).padding(interior),
                            clave.substringAfter('/', "").ifEmpty { null }, { apartado = it }, buscando)
                        Pestana.NAUTA -> PantallaNauta(margen.verticalScroll(rememberScrollState()).padding(interior))
                    }
                }
            }
            }
        }
        if (!menu.isOpen) BordeMenu({ moverMenu(true) }, Modifier.align(Alignment.CenterStart).padding(bottom = 120.dp))
        }
        }
        }
    } }
    }
}

/** Tema, letra grande y animaciones se recuerdan al cerrar la app. */
object AparienciaGuardada {
    private fun prefs(c: android.content.Context) = c.getSharedPreferences("apariencia", android.content.Context.MODE_PRIVATE)
    fun leer(c: android.content.Context): AjustesApariencia = prefs(c).let { p ->
        AjustesApariencia(
            runCatching { org.arviko.connect.core.designsystem.ModoTema.valueOf(p.getString("modo", null)!!) }
                .getOrDefault(org.arviko.connect.core.designsystem.ModoTema.SISTEMA),
            p.getBoolean("reducir", false),
            runCatching { org.arviko.connect.core.designsystem.TamanoLetra.valueOf(p.getString("tamano", null)!!) }
                .getOrElse { if (p.getBoolean("letra", false)) org.arviko.connect.core.designsystem.TamanoLetra.GRANDE else org.arviko.connect.core.designsystem.TamanoLetra.NORMAL },
            p.getBoolean("negro", true),
            p.getBoolean("cristal", false))
    }
    fun guardar(c: android.content.Context, a: AjustesApariencia) =
        prefs(c).edit().putString("modo", a.modo.name).putBoolean("reducir", a.reducirAnimaciones).putString("tamano", a.tamanoLetra.name).putBoolean("negro", a.negroPuro).putBoolean("cristal", a.cristal).apply()
}

private val GuardadoApariencia = androidx.compose.runtime.saveable.Saver<AjustesApariencia, List<Any>>(
    save = { listOf(it.modo.name, it.reducirAnimaciones, it.tamanoLetra.name, it.negroPuro, it.cristal) },
    restore = { AjustesApariencia(org.arviko.connect.core.designsystem.ModoTema.valueOf(it[0] as String), it[1] as Boolean,
        org.arviko.connect.core.designsystem.TamanoLetra.valueOf(it[2] as String), it[3] as Boolean, it.getOrNull(4) as? Boolean ?: false) },
)

@Composable
private fun BarraSuperior(pestana: Pestana, tituloAbierto: String?, abrirMenu: () -> Unit, volver: () -> Unit,
    acciones: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 2.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (tituloAbierto == null) androidx.compose.material3.IconButton(onClick = abrirMenu, modifier = Modifier.pulsable()) {
            Icon(Iconos.Menu, contentDescription = "Abrir menú")
        } else androidx.compose.material3.IconButton(onClick = volver, modifier = Modifier.pulsable()) {
            Icon(Iconos.Atras, contentDescription = "Volver")
        }
        val titulo = tituloAbierto ?: if (pestana == Pestana.INICIO) "Tu línea hoy" else pestana.titulo
        val detalle = if (tituloAbierto == null) detalleCabecera(pestana) else ""
        val apilado = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
        // Con letra muy grande el detalle («SIM 1 · Principal») no cabe al lado del título y se cortaba: baja a su línea.
        val textoTitulo: @Composable () -> Unit = { Text(titulo, style = MaterialTheme.typography.titleLarge,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }) }
        if (apilado) Column(Modifier.weight(1f)) {
            textoTitulo()
            if (detalle.isNotEmpty()) Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        } else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            textoTitulo()
            if (detalle.isNotEmpty()) Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        }
        if (tituloAbierto == null) acciones()
        if (pestana != Pestana.INICIO) ArvikoCabecera(pestana)
    }
}

@Composable
private fun detalleCabecera(pestana: Pestana): String {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    return when (pestana) {
        Pestana.INICIO -> saludoDeLaHora(androidx.compose.runtime.remember { java.time.LocalTime.now().hour })
        Pestana.COMPRAR -> LocalTelefonia.current?.let { t -> t.sim?.let { org.arviko.connect.datos.SimsPersonales.etiqueta(contexto, it, t.sims.size > 1) } }.orEmpty()
        Pestana.NAUTA -> "Wi-Fi y Hogar"
        Pestana.MAS -> "versión ${org.arviko.connect.BuildConfig.VERSION_NAME}"
    }
}

@Composable
private fun BarraInferior(actual: Pestana?, alElegir: (Pestana) -> Unit) {
    val c = MaterialTheme.colorScheme
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    val vidrio = cristalActivo()
    val forma = RoundedCornerShape(50)
    val azul = org.arviko.connect.core.designsystem.Marca.Azul
    Box(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to c.background.copy(alpha = 0f), 0.14f to c.background.copy(alpha = 0.97f), 0.3f to c.background))
        .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        // Cuatro pestañas en una píldora no caben con letra 2.0: la barra se queda en 1.3, el resto de la app sigue la letra elegida.
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, minOf(d.fontScale, 1.3f))) {
        androidx.compose.material3.Surface(Modifier.fillMaxWidth().widthIn(max = 520.dp).cristal(forma, conFondo = true), shape = forma,
            color = if (vidrio) androidx.compose.ui.graphics.Color.Transparent else c.surfaceContainer,
            border = androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.8f)), shadowElevation = if (vidrio) 0.dp else 12.dp) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(6.dp)) {
                val hueco = 4.dp
                val ancho = (maxWidth - hueco * (Pestana.entries.size - 1)) / Pestana.entries.size
                val indice = actual?.ordinal ?: -1
                val destinoX = with(androidx.compose.ui.platform.LocalDensity.current) { ((ancho + hueco) * indice.coerceAtLeast(0)).toPx() }
                val x by androidx.compose.animation.core.animateFloatAsState(destinoX,
                    if (quieta) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f), label = "píldora")
                val visible by androidx.compose.animation.core.animateFloatAsState(if (indice >= 0) 1f else 0f,
                    if (quieta) androidx.compose.animation.core.snap() else tween(180), label = "píldora-visible")
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.width(ancho).fillMaxHeight().graphicsLayer { translationX = x; alpha = visible }
                        .then(if (quieta) Modifier else Modifier.shadow(8.dp, forma, ambientColor = azul, spotColor = azul))
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(org.arviko.connect.core.designsystem.Marca.AzulClaro, azul)), forma))
                }
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                    Pestana.entries.forEach { p ->
                        val elegida = p == actual
                        Box(Modifier.weight(1f).heightIn(min = 54.dp).clip(forma).selectable(elegida, role = Role.Tab, onClick = { alElegir(p) }).pulsable(),
                            contentAlignment = Alignment.Center) {
                            val color = if (elegida) androidx.compose.ui.graphics.Color.White else c.onSurfaceVariant
                            Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(p.icono, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                                Text(p.titulo, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, softWrap = false,
                                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp,
                                        maxFontSize = MaterialTheme.typography.labelSmall.fontSize, stepSize = 0.5.sp),
                                    fontWeight = if (elegida) androidx.compose.ui.text.font.FontWeight.Bold else null)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private val ANCHO_PILDORA = 54.dp

/** En horizontal los botones de Android y la cámara quedan a un lado, no abajo. */
@Composable
private fun Modifier.sinBotonesDeAndroidALosLados(): Modifier = windowInsetsPadding(
    WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal))

@Composable
private fun Modifier.halo(negroPuro: Boolean): Modifier {
    val c = MaterialTheme.colorScheme
    if (negroPuro) return this
    val oscuro = c.background.luminance() < 0.2f
    val tono = org.arviko.connect.core.designsystem.Marca.Azul.copy(alpha = if (oscuro) 0.12f else 0.05f)
    return drawBehind {
        drawRect(androidx.compose.ui.graphics.Brush.radialGradient(listOf(tono, androidx.compose.ui.graphics.Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(size.width * 0.05f, 0f), radius = size.width * 0.95f))
    }
}

/**
 * En Inicio, deslizar el dedo a la derecha desde cualquier punto abre el menú. Va dentro del scroll para
 * ver el gesto antes que él; si una lista horizontal o el deslizador de confirmar ya se llevó el gesto,
 * no hace nada. El borde izquierdo es el «atrás» de Android: ese no se toca.
 */
internal fun Modifier.abrirMenuDeslizando(abrir: () -> Unit): Modifier = pointerInput(Unit) {
    val umbral = 56.dp.toPx()
    awaitEachGesture {
        val abajo = awaitFirstDown(requireUnconsumed = false)
        var recorrido = 0f
        val inicio = awaitHorizontalTouchSlopOrCancellation(abajo.id) { c, sobra ->
            if (sobra > 0f) { c.consume(); recorrido = sobra }
        } ?: return@awaitEachGesture
        var abierto = false
        horizontalDrag(inicio.id) { c ->
            recorrido += c.positionChange().x
            c.consume()
            if (!abierto && recorrido > umbral) { abierto = true; abrir() }
        }
    }
}

/**
 * Iconos de la barra de estado según el tema de la APP, no el del teléfono: con el tema claro elegido en un
 * teléfono oscuro salían blancos sobre fondo claro. Con navegación de 3 botones, la barra de abajo lleva el
 * color del fondo para que nada quede debajo de los botones.
 */
@Composable
private fun BarrasDelSistema() {
    val actividad = androidx.activity.compose.LocalActivity.current as? androidx.activity.ComponentActivity ?: return
    val fondo = MaterialTheme.colorScheme.background
    val oscuro = fondo.luminance() < 0.5f
    androidx.compose.runtime.DisposableEffect(oscuro, fondo) {
        val tono = fondo.toArgb()
        actividad.enableEdgeToEdge(
            statusBarStyle = if (oscuro) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = if (oscuro) androidx.activity.SystemBarStyle.dark(tono) else androidx.activity.SystemBarStyle.light(tono, tono))
        onDispose { }
    }
}
