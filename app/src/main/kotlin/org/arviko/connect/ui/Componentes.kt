package org.arviko.connect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.designsystem.esNegroPuro
import org.arviko.connect.core.designsystem.sinAnimaciones

/** Título de pantalla con subtítulo y, si se pide, ARVIKO a la derecha. */
@Composable
fun Encabezado(titulo: String, modifier: Modifier = Modifier, subtitulo: String? = null, mascota: EstadoMascota? = null) {
    Row(modifier.fillMaxWidth().padding(bottom = ConnectTheme.espaciado.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val negro = esNegroPuro()
        val conMascota = mascota ?: if (negro && subtitulo != null) EstadoMascota.ALEGRE else null
        if (conMascota != null) {
            if (negro) MascotaQueSaluda(conMascota) else ArvikoTocable(conMascota, 72.dp)
        }
    }
}

/** Tarjeta de bloque con icono y título (Ajustes, Nauta). */
@Composable
fun Bloque(titulo: String, icono: ImageVector?, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val quieta = sinAnimaciones()
    Surface(
        modifier.fillMaxWidth().then(if (quieta) Modifier else Modifier.animateContentSize()),
        shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = bordeTarjeta(),
    ) {
        Column(Modifier.padding(ConnectTheme.espaciado.l)) {
            if (titulo.isNotEmpty() || icono != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = ConnectTheme.espaciado.s)) {
                if (icono != null) CajaIcono(icono, MaterialTheme.colorScheme.primary, 36.dp)
                Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            contenido()
        }
    }
}

/** Pastilla pequeña: «hace 2 h», «35 días», «2 GB». */
@Composable
fun Etiqueta(texto: String, fondo: Color, color: Color, icono: ImageVector? = null) {
    Surface(shape = RoundedCornerShape(50), color = fondo, contentColor = color) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icono != null) Icon(icono, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Icono sobre un cuadrito de color suave. */
@Composable
fun IconoEnCaja(icono: ImageVector, fondo: Color, color: Color, tamano: Dp = 44.dp) {
    if (esNegroPuro()) return CajaIcono(icono, color, tamano)
    Surface(color = fondo, contentColor = color, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(tamano)) {
        Box(contentAlignment = Alignment.Center) { Icon(icono, contentDescription = null, modifier = Modifier.size(tamano * 0.5f)) }
    }
}

/** Icono en caja tintada (estilo premium ARVIKO). En negro puro, icono suelto en cian como en Shop. */
@Composable
fun CajaIcono(icono: ImageVector, color: Color, tamano: Dp = 36.dp) {
    if (esNegroPuro()) {
        Box(Modifier.size(tamano), contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(tamano * 0.7f))
        }
        return
    }
    Box(Modifier.size(tamano).background(color.copy(alpha = 0.16f), RoundedCornerShape(tamano * 0.32f)), contentAlignment = Alignment.Center) {
        Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(tamano * 0.55f))
    }
}

/** Azul de marca para el botón principal: blanco encima da 4,56:1 (AA) en oscuro y en claro. */
val AZUL_BOTON = Color(0xFF0A6CFF)

/**
 * El ÚNICO botón principal de la app: sólido #0A6CFF y texto blanco. Secundario = OutlinedButton;
 * destructivo = rojo (cerrar sesión, borrar). Así todos los botones se ven de la misma familia.
 */
@Composable
fun BotonPrincipal(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    colors: androidx.compose.material3.ButtonColors = androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = AZUL_BOTON, contentColor = Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    vidrio: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val deCristal = vidrio && enabled && cristalActivo()
    androidx.compose.material3.Button(onClick = onClick,
        modifier = (if (interactionSource == null) modifier.pulsable(enabled) else modifier).then(if (deCristal) Modifier.cristalDeColor(shape, listOf(AZUL_CRISTAL)) else Modifier),
        enabled = enabled, shape = shape,
        colors = if (deCristal) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White) else colors,
        elevation = null, contentPadding = contentPadding, interactionSource = interactionSource, content = content)
}

/** Borde fino de tarjeta; en negro puro no lleva, como Ajustes y Shop: la tarjeta azul noche ya se separa del fondo. */
@Composable
fun bordeTarjeta(color: Color = MaterialTheme.colorScheme.outlineVariant): androidx.compose.foundation.BorderStroke? =
    if (esNegroPuro()) null else androidx.compose.foundation.BorderStroke(1.dp, color)

@Composable
fun acentoElegido(): Color = if (esNegroPuro()) MaterialTheme.colorScheme.secondary else org.arviko.connect.core.designsystem.Marca.AzulClaro

/** ARVIKO entra con un rebote y, si lo tocas, reacciona con una frase. */
@Composable
private fun MascotaQueSaluda(estado: EstadoMascota) {
    Box { MascotaEntrada(estado, 72.dp) { e -> ArvikoTocable(e, 72.dp) } }
}
