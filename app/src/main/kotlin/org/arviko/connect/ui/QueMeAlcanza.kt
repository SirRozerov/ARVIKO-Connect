package org.arviko.connect.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.catalog.Plan
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.Moneda
import kotlin.math.roundToLong

data class Alcance(val saldoCentimos: Long, val alcanzan: List<Plan>, val siguiente: Plan?, val faltaCentimos: Long?)

internal fun Plan.centimos(): Long = (precio * 100).roundToLong()

/** Solo planes verificados que ARVIKO sabe comprar por *133#; el más caro que alcanza va primero. */
fun queMeAlcanza(saldoCentimos: Long, planes: List<Plan>): Alcance {
    val comprables = planes.filter { it.verificado && it.moneda == Moneda.CUP && seCompraAqui(it) }
    val alcanzan = comprables.filter { it.centimos() <= saldoCentimos }.sortedWith(compareByDescending<Plan> { it.centimos() }.thenBy { it.nombre })
    val siguiente = comprables.filter { it.centimos() > saldoCentimos }.minWithOrNull(compareBy<Plan> { it.centimos() }.thenBy { it.nombre })
    return Alcance(saldoCentimos, alcanzan, siguiente, siguiente?.let { it.centimos() - saldoCentimos })
}

internal fun saldoCupDe(respuesta: String?): Long? =
    (principalDe(org.arviko.connect.core.model.TipoConsulta.SALDO, respuesta)?.cantidad as? Cantidad.Dinero)
        ?.takeIf { it.moneda == Moneda.CUP }?.centimos

internal fun resumenAlcance(a: Alcance): String = when (a.alcanzan.size) {
    0 -> a.siguiente?.let { "Te faltan ${cupTexto(a.faltaCentimos!!)} para ${it.nombre}" } ?: "Con tu saldo aún no alcanza para un plan"
    1 -> "Con tu saldo te alcanza para ${a.alcanzan.first().nombre}"
    else -> "Con tu saldo te alcanzan ${a.alcanzan.size} planes"
}

private fun cupTexto(centimos: Long) = "${cantidadTexto(centimos / 100.0)} CUP"

@Composable
fun LineaAlcance(a: Alcance, abrir: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = c.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.clickable(role = Role.Button, onClickLabel = "Ver qué me alcanza", onClick = abrir)
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp).testTag("linea-alcance"),
            verticalAlignment = Alignment.CenterVertically) {
            Mascota(if (a.alcanzan.isEmpty()) EstadoMascota.TRISTE else EstadoMascota.ALEGRE, tamano = 36.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("¿Qué me alcanza?", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Text(resumenAlcance(a), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.Bold)
            }
            Icon(Iconos.Comprar, null, tint = c.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun TarjetaAlcance(a: Alcance, comprar: (Plan) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.surfaceContainer, shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant), modifier = modifier.fillMaxWidth().testTag("tarjeta-alcance")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Mascota(if (a.alcanzan.isEmpty()) EstadoMascota.TRISTE else EstadoMascota.SORPRENDIDO, tamano = 40.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("¿Qué me alcanza?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text("Con tu último saldo: ${cupTexto(a.saldoCentimos)}", style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = CIFRAS),
                        color = c.onSurfaceVariant)
                }
            }
            a.alcanzan.take(MAX_VISIBLES).forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(p.nombre, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text((p.contenido.resumen() + "${precioTexto(p.precio)} CUP").joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = CIFRAS), color = c.onSurfaceVariant)
                    }
                    TextButton(onClick = { comprar(p) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Comprar") }
                }
            }
            if (a.alcanzan.size > MAX_VISIBLES) Text("Y ${a.alcanzan.size - MAX_VISIBLES} más en la lista de abajo.",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            a.siguiente?.let { s ->
                Text("Te faltan ${cupTexto(a.faltaCentimos!!)} para ${s.nombre} (${precioTexto(s.precio)} CUP).",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = CIFRAS), color = c.primary, fontWeight = FontWeight.SemiBold)
            }
            Text("Es una guía: el saldo puede haber cambiado desde la última consulta.", style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant)
        }
    }
}

private const val MAX_VISIBLES = 4
