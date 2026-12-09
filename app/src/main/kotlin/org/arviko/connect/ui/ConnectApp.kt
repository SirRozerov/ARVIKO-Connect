package org.arviko.connect.ui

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    bloqueo: org.arviko.connect.datos.Bloqueo? = null, pedirHuella: () -> (() -> Unit)? = { null }) {
    var pestana by rememberSaveable { mutableStateOf(pestanaInicial) }
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var apariencia by rememberSaveable(stateSaver = GuardadoApariencia) { mutableStateOf(aparienciaInicial) }
    var verPermisos by rememberSaveable { mutableStateOf(primerArranque) }
    // Un atajo del icono lleva a Inicio, que lo atiende.
    androidx.compose.runtime.LaunchedEffect(Favoritos.pendiente) { if (Favoritos.pendiente != null) pestana = Pestana.INICIO }
    ConnectTheme(apariencia) { if (bloqueo?.bloqueada == true) PantallaBloqueo(bloqueo, pedirHuella()) else if (verPermisos) PantallaPermisos { verPermisos = false } else ConTelefonia {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = { BarraInferior(pestana) { pestana = it } },
        ) { relleno ->
            val e = ConnectTheme.espaciado
            val margen = Modifier.fillMaxSize().statusBarsPadding()
            val interior = PaddingValues(start = e.l, end = e.l, top = e.l, bottom = relleno.calculateBottomPadding() + e.l)
            // Cambio de pestaña: fundido corto (nada si las animaciones están quitadas).
            val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
            AnimatedContent(pestana, label = "pestaña", transitionSpec = {
                if (quieta) EnterTransition.None togetherWith ExitTransition.None
                else (fadeIn(tween(200, delayMillis = 60)) + slideInVertically(tween(260)) { it / 40 }) togetherWith fadeOut(tween(90))
            }) { actual -> when (actual) {
                Pestana.INICIO -> PantallaInicio({ pestana = it }, margen.verticalScroll(rememberScrollState()).padding(interior))
                Pestana.COMPRAR -> PantallaComprar(interior, margen)
                Pestana.MAS -> PantallaAjustes(apariencia, { apariencia = it; AparienciaGuardada.guardar(contexto, it) }, margen.verticalScroll(rememberScrollState()).padding(interior))
                Pestana.NAUTA -> PantallaNauta(margen.verticalScroll(rememberScrollState()).padding(interior))
            } }
        }
    } }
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
private fun BarraInferior(actual: Pestana, alElegir: (Pestana) -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(Modifier.fillMaxWidth().widthIn(max = 520.dp), shape = RoundedCornerShape(50), color = c.surfaceContainerHigh,
            shadowElevation = 6.dp) {
            Row(Modifier.padding(6.dp).selectableGroup(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Pestana.entries.forEach { p ->
                    val elegida = p == actual
                    Surface(color = if (elegida) c.primaryContainer else c.surfaceContainerHigh,
                        contentColor = if (elegida) c.onPrimaryContainer else c.onSurfaceVariant, shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            .selectable(elegida, role = Role.Tab, onClick = { alElegir(p) })) {
                        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(p.icono, contentDescription = null, modifier = Modifier.size(22.dp))
                            Text(p.titulo, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
