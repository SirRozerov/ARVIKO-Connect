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

/**
 * Móvil: todo lo de la línea en un sitio. Las consultas van de verdad por USSD con la SIM elegida
 * y cada respuesta de ETECSA se enseña tal cual, con su antigüedad. Transferir y recargar con
 * código llegan más adelante.
 */
@Composable
fun PantallaMovil(modifier: Modifier = Modifier) {
    val t = LocalTelefonia.current
    val catalogo = remember { CargadorCatalogo.incluido() }
    val codigos = remember { catalogo.codigos.associateBy { it.id } }
    var pronto by rememberSaveable { mutableStateOf<String?>(null) }
    val e = ConnectTheme.espaciado
    val c = MaterialTheme.colorScheme
    val ultimas = t?.ultimas()?.value.orEmpty().associateBy { it.tipo }
    val ahora = System.currentTimeMillis()

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado("Tu móvil", subtitulo = "Consultas, transferencias y recargas", mascota = t?.mascota)
        if (t != null) ElegirSim(t)
        (t?.aviso ?: pronto)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = ConnectTheme.estado.aviso,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }

        Bloque("Consultar", Iconos.Saldo, Modifier.aparecer(1)) {
            val consultas = catalogo.codigos.filter { it.tipo == TipoCodigo.CONSULTA }
            consultas.forEachIndexed { i, cod ->
                if (i > 0) HorizontalDivider(color = c.outlineVariant)
                val tipo = cod.tipoConsulta()
                val ultima = tipo?.let { ultimas[it.name] }
                FilaCodigo(cod, accion = if (t?.enCurso == tipo && tipo != null) "Consultando…" else "Consultar",
                    respuesta = ultima?.let { it.respuesta to antiguedad(it.fechaMs, ahora) }) {
                    if (t != null && tipo != null) t.consultar(tipo, cod.codigo)
                }
            }
            Text("Las respuestas son de ETECSA, tal cual llegan, y se guardan solo en este teléfono.",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = e.s))
        }

        Bloque("Transferir saldo", Iconos.Transferir, Modifier.aparecer(2)) {
            Text("Envía saldo a otro número Cubacel con el menú oficial de ETECSA.", style = MaterialTheme.typography.bodyMedium)
            Text("Tu PIN de transferencia no se guarda nunca: lo escribes tú cada vez.", style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant, modifier = Modifier.padding(top = e.xs))
            Button(onClick = { pronto = "Las transferencias guiadas llegarán pronto. Mientras, usa el menú oficial *234#." },
                modifier = Modifier.fillMaxWidth().padding(top = e.s).heightIn(min = 48.dp)) {
                Text("Transferir saldo")
            }
            codigos["menu_transferencias"]?.let { Codigo("Menú oficial: ${it.codigo}") }
        }

        Bloque("Recargar", Iconos.Recargar, Modifier.aparecer(3)) {
            Text("Recarga con el código de tu tarjeta. ARVIKO solo lo marca por ti.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { pronto = "«Recargar con código» llegará pronto." },
                modifier = Modifier.fillMaxWidth().padding(top = e.s).heightIn(min = 48.dp)) {
                Text("Recargar con código")
            }
        }

        Bloque("Llamadas especiales", Iconos.Llamar, Modifier.aparecer(4)) {
            Text("Se abre el marcador con el código delante: escribe el número y llama.", style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant)
            listOfNotNull(codigos["cobro_revertido"], codigos["numero_privado"]).forEachIndexed { i, cod ->
                if (i > 0) HorizontalDivider(color = c.outlineVariant)
                FilaCodigo(cod, accion = "Usar") { t?.marcar(cod.codigo) }
            }
        }
    }
}

@Composable
private fun FilaCodigo(cod: CodigoUssd, accion: String = "Consultar", respuesta: Pair<String, String>? = null, alPulsar: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(cod.nombre(), style = MaterialTheme.typography.bodyLarge)
                Codigo(cod.codigo)
            }
            val toque = remember { MutableInteractionSource() }
            OutlinedButton(onClick = alPulsar, interactionSource = toque, modifier = Modifier.heightIn(min = 48.dp).rebote(toque)) { Text(accion) }
        }
        respuesta?.let { (texto, cuando) -> RespuestaEtecsa(texto, cuando) }
    }
}

/** Respuesta de ETECSA tal cual, con cuándo llegó. */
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

/** El código USSD tal cual se marca, en letra de ancho fijo para leerlo bien. */
@Composable
private fun Codigo(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.secondary)
}
