package org.arviko.connect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.datos.HistorialNauta
import org.arviko.connect.datos.SesionPasada
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ES = Locale.forLanguageTag("es")
private val DIA_HORA = DateTimeFormatter.ofPattern("d MMM, HH:mm", ES)

internal fun duracionTexto(minutos: Long): String = when {
    minutos < 60 -> "$minutos min"
    minutos % 60 == 0L -> "${minutos / 60} h"
    else -> "${minutos / 60} h ${minutos % 60} min"
}

@Composable
fun BloqueHistorialNauta(modifier: Modifier = Modifier, sesiones: List<SesionPasada>? = null, hoy: YearMonth = YearMonth.now()) {
    val contexto = LocalContext.current
    val vista = LocalInspectionMode.current
    val version = HistorialNauta.version
    val lista = sesiones ?: remember(version) { if (vista) emptyList() else HistorialNauta.lista(contexto) }
    Bloque("Tu historial Nauta", Iconos.Reloj, modifier.testTag("historial-nauta")) {
        if (lista.isEmpty()) {
            Text("Aquí verás cuántas horas navegas cada mes. Se guarda solo en este teléfono, sin contraseñas.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Bloque
        }
        val meses = remember(lista, hoy) { HistorialNauta.minutosPorMes(lista, hoy) }
        val esteMes = meses.last().second
        Text("Este mes: ${duracionTexto(esteMes)}", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS),
            fontWeight = FontWeight.Bold)
        BarrasMeses(meses, Modifier.padding(top = 8.dp))
        Text("Últimas sesiones", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp))
        lista.sortedByDescending { it.inicioMs }.take(5).forEach { s ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(s.alias, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                Text(DIA_HORA.format(Instant.ofEpochMilli(s.inicioMs).atZone(ZoneId.systemDefault())) + " · " + duracionTexto(s.minutos),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = CIFRAS), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BarrasMeses(meses: List<Pair<YearMonth, Long>>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val tope = (meses.maxOf { it.second }).coerceAtLeast(1)
    val descripcion = meses.joinToString(", ") { (m, v) -> "${m.month.getDisplayName(TextStyle.FULL, ES)}: ${duracionTexto(v)}" }
    Column(modifier.fillMaxWidth().semantics { contentDescription = "Horas por mes. $descripcion" }) {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val hueco = size.width / meses.size
            val ancho = hueco * 0.56f
            meses.forEachIndexed { i, (_, v) ->
                val alto = if (v == 0L) 3f else (size.height * v / tope).coerceAtLeast(6f)
                val x = hueco * i + (hueco - ancho) / 2
                drawRoundRect(if (i == meses.lastIndex) c.primary else c.primary.copy(alpha = 0.4f), Offset(x, size.height - alto),
                    Size(ancho, alto), CornerRadius(6f, 6f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            meses.forEach { (m, v) ->
                Column(Modifier.weight(1f)) {
                    Text(m.month.getDisplayName(TextStyle.SHORT, ES).trimEnd('.'), style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), color = c.onSurfaceVariant)
                    Text(if (v >= 60) "${v / 60} h" else "$v m", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = CIFRAS),
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
