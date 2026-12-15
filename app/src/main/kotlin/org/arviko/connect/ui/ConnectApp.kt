package org.arviko.connect.ui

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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota

enum class Pestana(val titulo: String, val icono: ImageVector) {
    INICIO("Inicio", Iconos.Inicio),
    COMPRAR("Comprar", Iconos.Comprar),
    NAUTA("Nauta", Iconos.Wifi),
    MAS("Más", Iconos.Mas),
}

/**
 * Raíz de la app: tema, contenido de la pestaña y la barra inferior flotante (como en Shop).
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
    val versionTraje = org.arviko.connect.datos.Trajes.version
    val traje = androidx.compose.runtime.remember(versionTraje) { org.arviko.connect.datos.Trajes.elegido(contexto) }
    androidx.compose.runtime.CompositionLocalProvider(org.arviko.connect.core.designsystem.LocalGamaBaja provides gamaBaja,
        org.arviko.connect.core.designsystem.LocalTraje provides traje) {
    ConnectTheme(apariencia) { if (bloqueo?.bloqueada == true) PantallaBloqueo(bloqueo, pedirHuella()) else if (verPermisos) PantallaPermisos { verPermisos = false } else ConTelefonia {
        val menu = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
        val alcance = androidx.compose.runtime.rememberCoroutineScope()
        val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
        var seccion by rememberSaveable { mutableStateOf<SeccionMenu?>(null) }
        val moverMenu = { abrir: Boolean ->
            val destino = if (abrir) androidx.compose.material3.DrawerValue.Open else androidx.compose.material3.DrawerValue.Closed
            alcance.launch { if (quieta) menu.snapTo(destino) else if (abrir) menu.open() else menu.close() }; Unit
        }
        androidx.activity.compose.BackHandler(menu.isOpen) { moverMenu(false) }
        androidx.activity.compose.BackHandler(!menu.isOpen && seccion != null) { seccion = null }
        // Con el menú cerrado, el arrastre solo nace en BordeMenu: si no, choca con el gesto «atrás» y con las listas horizontales.
        androidx.compose.material3.ModalNavigationDrawer(drawerState = menu, gesturesEnabled = menu.isOpen || menu.isAnimationRunning,
            drawerContent = { ContenidoMenu(pestana, seccion, { pestana = it; seccion = null; moverMenu(false) }, { seccion = it; moverMenu(false) }) }) {
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = { BarraInferior(if (seccion == null) pestana else null) { pestana = it; seccion = null } },
        ) { relleno ->
            val e = ConnectTheme.espaciado
            Column(Modifier.fillMaxSize().halo(org.arviko.connect.core.designsystem.esNegroPuro()).statusBarsPadding()) {
                BarraSuperior(seccion, { moverMenu(true) }, { seccion = null })
                val margen = Modifier.fillMaxSize()
                val interior = PaddingValues(start = e.l, end = e.l, top = e.s, bottom = relleno.calculateBottomPadding() + e.l)
                AnimatedContent(seccion?.name ?: pestana.name, Modifier.weight(1f), label = "pestaña", transitionSpec = {
                    if (quieta) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(tween(200, delayMillis = 60)) + slideInVertically(tween(260)) { it / 40 }) togetherWith fadeOut(tween(90))
                }) { clave ->
                    val s = SeccionMenu.entries.firstOrNull { it.name == clave }
                    if (s != null) PaginaSeccion(s, margen.verticalScroll(rememberScrollState()).padding(interior))
                    else when (Pestana.valueOf(clave)) {
                        Pestana.INICIO -> PantallaInicio({ pestana = it }, margen.verticalScroll(rememberScrollState()).padding(interior))
                        Pestana.COMPRAR -> PantallaComprar(interior, margen)
                        Pestana.MAS -> PantallaAjustes(apariencia, { apariencia = it; AparienciaGuardada.guardar(contexto, it) }, margen.verticalScroll(rememberScrollState()).padding(interior))
                        Pestana.NAUTA -> PantallaNauta(margen.verticalScroll(rememberScrollState()).padding(interior))
                    }
                }
            }
        }
        if (!menu.isOpen) BordeMenu({ moverMenu(true) }, Modifier.align(Alignment.CenterStart).padding(bottom = 120.dp))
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
            p.getBoolean("negro", false))
    }
    fun guardar(c: android.content.Context, a: AjustesApariencia) =
        prefs(c).edit().putString("modo", a.modo.name).putBoolean("reducir", a.reducirAnimaciones).putString("tamano", a.tamanoLetra.name).putBoolean("negro", a.negroPuro).apply()
}

private val GuardadoApariencia = androidx.compose.runtime.saveable.Saver<AjustesApariencia, List<Any>>(
    save = { listOf(it.modo.name, it.reducirAnimaciones, it.tamanoLetra.name, it.negroPuro) },
    restore = { AjustesApariencia(org.arviko.connect.core.designsystem.ModoTema.valueOf(it[0] as String), it[1] as Boolean,
        org.arviko.connect.core.designsystem.TamanoLetra.valueOf(it[2] as String), it[3] as Boolean) },
)

@Composable
private fun BarraSuperior(seccion: SeccionMenu?, abrirMenu: () -> Unit, volver: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (seccion == null) androidx.compose.material3.IconButton(onClick = abrirMenu) {
            Icon(Iconos.Menu, contentDescription = "Abrir menú")
        } else androidx.compose.material3.IconButton(onClick = volver) {
            Icon(Iconos.Atras, contentDescription = "Volver")
        }
    }
}

@Composable
private fun BarraInferior(actual: Pestana?, alElegir: (Pestana) -> Unit) {
    val c = MaterialTheme.colorScheme
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    val negro = org.arviko.connect.core.designsystem.esNegroPuro()
    // Pastilla flotante translúcida (sin desenfoque: barato en gama baja); la pestaña activa, en degradado azul.
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Surface(Modifier.fillMaxWidth().widthIn(max = 520.dp), shape = RoundedCornerShape(50), color = c.surfaceContainer.copy(alpha = 0.94f),
            border = androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant), shadowElevation = 10.dp) {
            Row(Modifier.padding(6.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Pestana.entries.forEach { p ->
                    val elegida = p == actual
                    val fondo by androidx.compose.animation.core.animateFloatAsState(if (elegida) 1f else 0f,
                        if (quieta) androidx.compose.animation.core.snap() else tween(220), label = "pestaña")
                    Box(Modifier.weight(1f).heightIn(min = 54.dp)
                        .then(if (fondo > 0f) Modifier.shadow((6 * fondo).dp, RoundedCornerShape(50), ambientColor = org.arviko.connect.core.designsystem.Marca.Azul,
                            spotColor = org.arviko.connect.core.designsystem.Marca.Azul) else Modifier)
                        .clip(RoundedCornerShape(50))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(org.arviko.connect.core.designsystem.Marca.Azul,
                            org.arviko.connect.core.designsystem.Marca.AzulClaro)), alpha = fondo)
                        .selectable(elegida, role = Role.Tab, onClick = { alElegir(p) }), contentAlignment = Alignment.Center) {
                        val color = if (elegida) androidx.compose.ui.graphics.Color.White else c.onSurfaceVariant
                        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (negro) Box(Modifier.padding(bottom = 2.dp).size(4.dp)
                                .background(if (elegida) org.arviko.connect.core.designsystem.Marca.Cian else androidx.compose.ui.graphics.Color.Transparent))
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

/** Halo azul suave arriba a la izquierda (estilo ARVIKO); en negro puro, estrellas cian. Solo dibuja: no recompone. */
@Composable
private fun Modifier.halo(negroPuro: Boolean): Modifier {
    val c = MaterialTheme.colorScheme
    if (negroPuro) return estrellasArviko()
    val oscuro = c.background.luminance() < 0.2f
    val tono = org.arviko.connect.core.designsystem.Marca.Azul.copy(alpha = if (oscuro) 0.12f else 0.05f)
    return drawBehind {
        drawRect(androidx.compose.ui.graphics.Brush.radialGradient(listOf(tono, androidx.compose.ui.graphics.Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(size.width * 0.05f, 0f), radius = size.width * 0.95f))
    }
}
