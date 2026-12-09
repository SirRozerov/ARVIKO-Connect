package org.arviko.connect.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.catalog.CodigoUssd
import org.arviko.connect.core.catalog.TipoCodigo
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.datos.antiguedad
import kotlinx.coroutines.delay

/** Nombre corto y claro de cada código del catálogo («saldo» → «Saldo principal»). */
fun CodigoUssd.nombre(): String = when (id) {
    "saldo" -> "Saldo principal"
    "bono" -> "Bonos"
    "datos" -> "Datos"
    "voz" -> "Minutos"
    "sms" -> "SMS"
    "amigos" -> "Plan Amigos"
    "validacion" -> "Validación"
    "proxima_recarga" -> "Próxima recarga"
    "menu_planes" -> "Menú de planes"
    "menu_transferencias" -> "Menú de transferencias"
    "menu_recarga" -> "Recargar con código"
    "cobro_revertido" -> "Llamada con cobro revertido"
    "numero_privado" -> "Llamar con número privado"
    else -> id.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
fun RespuestaEtecsa(texto: String, cuando: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(color = c.surfaceContainerHigh, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(texto, style = MaterialTheme.typography.bodyMedium)
            Text("ETECSA · $cuando", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}
