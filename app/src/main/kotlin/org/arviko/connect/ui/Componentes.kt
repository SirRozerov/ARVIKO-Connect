package org.arviko.connect.ui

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
import org.arviko.connect.core.designsystem.sinAnimaciones

/** Título de pantalla con subtítulo y, si se pide, ARVIKO a la derecha. */
@Composable
fun Encabezado(titulo: String, modifier: Modifier = Modifier, subtitulo: String? = null, mascota: EstadoMascota? = null) {
    Row(modifier.fillMaxWidth().padding(bottom = ConnectTheme.espaciado.m), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (mascota != null) Mascota(mascota, tamano = 72.dp)
    }
}

/** Tarjeta de bloque con icono y título (Ajustes, Nauta). */
@Composable
fun Bloque(titulo: String, icono: ImageVector?, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val quieta = sinAnimaciones()
    Surface(
        modifier.fillMaxWidth().then(if (quieta) Modifier else Modifier.animateContentSize()),
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(ConnectTheme.espaciado.l)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = ConnectTheme.espaciado.s)) {
                if (icono != null) Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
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
    Surface(color = fondo, contentColor = color, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(tamano)) {
        Box(contentAlignment = Alignment.Center) { Icon(icono, contentDescription = null, modifier = Modifier.size(tamano * 0.5f)) }
    }
}

/** Aviso fijo de pantallas que aún usan datos inventados. */
@Composable
fun AvisoEjemplo(modifier: Modifier = Modifier) {
    Text("Datos de ejemplo: nada de esto es real todavía.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(vertical = ConnectTheme.espaciado.s))
}
