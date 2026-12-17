package org.arviko.connect.ui

import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.datos.Preferencias
import kotlin.math.roundToInt

private const val UMBRAL = 0.85f

internal fun lectorDePantalla(c: android.content.Context): Boolean =
    c.getSystemService(AccessibilityManager::class.java)?.let { it.isEnabled && it.isTouchExplorationEnabled } == true

/** Dinero de por medio: se confirma arrastrando hasta el final. Con TalkBack, un botón normal. */
@Composable
fun ConfirmarDeslizando(texto: String, alConfirmar: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val contexto = LocalContext.current
    val vista = LocalView.current
    if (remember { lectorDePantalla(contexto) }) {
        BotonPrincipal(onClick = { vibrar(vista, true); alConfirmar() }, enabled = enabled,
            modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("deslizar-confirmar")) { Text(texto) }
        return
    }
    val pulgar = with(LocalDensity.current) { 56.dp.toPx() }
    var ancho by remember { mutableIntStateOf(0) }
    var x by remember { mutableFloatStateOf(0f) }
    var hecho by remember { mutableStateOf(false) }
    val maximo = (ancho - pulgar).coerceAtLeast(1f)
    val activo = enabled && !hecho
    fun confirmar() { if (activo) { hecho = true; vibrar(vista, true); alConfirmar() } }
    val c = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp))
        .background(if (enabled) AZUL_BOTON.copy(alpha = 0.16f) else c.surfaceContainerHighest)
        .onSizeChanged { ancho = it.width }
        .testTag("deslizar-confirmar")
        .semantics {
            role = Role.Button; contentDescription = texto
            if (!activo) disabled()
            onClick(texto) { confirmar(); activo }
        }) {
        Text("$texto  ›››", Modifier.align(Alignment.Center).padding(start = 48.dp, end = 12.dp),
            color = if (enabled) c.onSurface.copy(alpha = 1f - (x / maximo).coerceIn(0f, 1f) * 0.7f) else c.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Box(Modifier.offset { IntOffset(x.roundToInt(), 0) }.size(56.dp).padding(4.dp).clip(CircleShape)
            .background(if (enabled) AZUL_BOTON else c.outline)
            .draggable(rememberDraggableState { d -> x = (x + d).coerceIn(0f, maximo) }, Orientation.Horizontal, enabled = activo,
                onDragStopped = {
                    if (x >= maximo * UMBRAL) { animate(x, maximo) { v, _ -> x = v }; confirmar() }
                    else animate(x, 0f) { v, _ -> x = v }
                }),
            contentAlignment = Alignment.Center) {
            Icon(Iconos.Flecha, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}

/** Toque corto del sistema; no pide permiso de vibración y respeta si el teléfono la tiene apagada. */
fun vibrar(vista: View, bien: Boolean) {
    if (!Preferencias.vibrar(vista.context)) return
    val efecto = if (android.os.Build.VERSION.SDK_INT >= 30) {
        if (bien) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
    } else if (bien) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.LONG_PRESS
    vista.performHapticFeedback(efecto)
}

/** El toque ligero de un botón: CONTEXT_CLICK existe desde Android 6, así que no hace falta otro camino. */
fun vibrarToque(vista: View) {
    if (Preferencias.vibrar(vista.context)) vista.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
}

/** Si el monto pasa el límite elegido en Ajustes, pide huella o el bloqueo del teléfono antes de seguir. */
fun conVerificacion(c: android.content.Context, centimos: Long, titulo: String, seguir: () -> Unit) {
    var a: android.content.Context? = c
    while (a is android.content.ContextWrapper && a !is org.arviko.connect.MainActivity) a = a.baseContext
    val actividad = a as? org.arviko.connect.MainActivity
    if (!Preferencias.pideVerificar(c, centimos) || actividad == null) seguir() else actividad.verificar(titulo, seguir)
}
