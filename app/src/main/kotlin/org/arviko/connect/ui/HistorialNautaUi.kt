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
    if (lista.isEmpty()) {
        Bloque("Este mes", Iconos.Reloj, modifier.testTag("historial-nauta")) {
            Text("Aquí verás cuántas horas navegas cada mes. Se guarda solo en este teléfono, sin contraseñas.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val meses = remember(lista, hoy) { HistorialNauta.minutosPorMes(lista, hoy) }
    val delMes = remember(lista, hoy) { lista.filter { YearMonth.from(Instant.ofEpochMilli(it.inicioMs).atZone(ZoneId.systemDefault())) == hoy } }
    Column(modifier.testTag("historial-nauta")) {
        TituloLista("Este mes")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DatoChico("Navegado", Modifier.weight(1f)) { CifraChica(duracionTexto(meses.last().second)) }
            DatoChico("Sesiones", Modifier.weight(1f)) { CifraChica(delMes.size.toString()) }
            DatoChico("Más larga", Modifier.weight(1f)) { CifraChica(duracionTexto(delMes.maxOfOrNull { it.minutos } ?: 0)) }
        }
        Bloque("Tus últimos meses", null) { BarrasMeses(meses) }
        TituloLista("Últimas sesiones")
        ListaPlana {
            lista.sortedByDescending { it.inicioMs }.take(5).forEach { s ->
                FilaPlana(s.alias, detalle = DIA_HORA.format(Instant.ofEpochMilli(s.inicioMs).atZone(ZoneId.systemDefault()))) {
                    Text(duracionTexto(s.minutos), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS))
                }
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
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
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
