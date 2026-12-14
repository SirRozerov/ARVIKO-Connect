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
import org.arviko.connect.core.catalog.CategoriaPlan
import org.arviko.connect.core.catalog.Plan
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.Moneda
import kotlin.math.roundToLong

/** Lo que alcanza en un tipo de paquete; [alcanzan] va del mejor (más grande) al más pequeño. */
data class GrupoAlcance(val titulo: String, val alcanzan: List<Plan>, val siguiente: Plan?, val faltaCentimos: Long?)

data class Alcance(val saldoCentimos: Long, val grupos: List<GrupoAlcance>) {
    val alcanzan: List<Plan> get() = grupos.flatMap { it.alcanzan }
    fun grupo(titulo: String) = grupos.firstOrNull { it.titulo == titulo }
}

internal fun Plan.centimos(): Long = (precio * 100).roundToLong()

// Roz (11 dic 2026): primero datos, luego SMS y luego voz. Mensajería (toDus) va al final.
private val GRUPOS = listOf(
    "Datos" to setOf(CategoriaPlan.DATOS, CategoriaPlan.COMBINADO),
    "SMS" to setOf(CategoriaPlan.SMS),
    "Voz" to setOf(CategoriaPlan.VOZ),
    "Mensajería" to setOf(CategoriaPlan.TODUS),
)

fun queMeAlcanza(saldoCentimos: Long, planes: List<Plan>): Alcance {
    val comprables = planes.filter { it.verificado && it.moneda == Moneda.CUP && seCompraAqui(it) }
    val grupos = GRUPOS.mapNotNull { (titulo, categorias) ->
        val del = comprables.filter { it.categoria in categorias }
        if (del.isEmpty()) return@mapNotNull null
        val alcanzan = del.filter { it.centimos() <= saldoCentimos }
            .sortedWith(compareByDescending<Plan> { it.centimos() }.thenByDescending { it.contenido.datosMb ?: 0 }.thenBy { it.nombre })
        val siguiente = del.filter { it.centimos() > saldoCentimos }.minWithOrNull(compareBy<Plan> { it.centimos() }.thenBy { it.nombre })
        GrupoAlcance(titulo, alcanzan, siguiente, siguiente?.let { it.centimos() - saldoCentimos })
    }
    return Alcance(saldoCentimos, grupos)
}

internal fun saldoCupDe(respuesta: String?): Long? =
    (principalDe(org.arviko.connect.core.model.TipoConsulta.SALDO, respuesta)?.cantidad as? Cantidad.Dinero)
        ?.takeIf { it.moneda == Moneda.CUP }?.centimos

internal fun fraseGrupo(g: GrupoAlcance): String = g.alcanzan.firstOrNull()?.let { "Te alcanza para ${it.nombre}" }
    ?: g.siguiente?.let { "Te faltan ${cupTexto(g.faltaCentimos!!)} para ${it.nombre}" } ?: "Sin paquetes"

internal fun resumenAlcance(a: Alcance): String = (a.grupo("Datos") ?: a.grupos.firstOrNull())?.let(::fraseGrupo) ?: "Sin paquetes para comprar aquí"

internal fun resumenSecundario(a: Alcance): String? = listOfNotNull(a.grupo("SMS"), a.grupo("Voz")).joinToString(" · ") { g ->
    g.alcanzan.firstOrNull()?.let { if (it.nombre.contains(g.titulo, ignoreCase = true)) it.nombre else "${g.titulo}: ${it.nombre}" }
        ?: "${g.titulo}: faltan ${cupTexto(g.faltaCentimos ?: 0)}"
}.ifEmpty { null }

private fun cupTexto(centimos: Long) = "${cantidadTexto(centimos / 100.0)} CUP"

@Composable
fun LineaAlcance(a: Alcance, abrir: () -> Unit, modifier: Modifier = Modifier, oculto: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val datos = a.grupo("Datos")
    Surface(shape = RoundedCornerShape(20.dp), color = c.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.clickable(role = Role.Button, onClickLabel = "Ver qué me alcanza", onClick = abrir)
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp).testTag("linea-alcance"),
            verticalAlignment = Alignment.CenterVertically) {
            Mascota(if (datos?.alcanzan.isNullOrEmpty()) EstadoMascota.TRISTE else EstadoMascota.ALEGRE, tamano = 36.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("¿Qué me alcanza?", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Text(if (oculto) "Toca para ver qué te alcanza" else resumenAlcance(a),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.Bold)
                if (!oculto) resumenSecundario(a)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = CIFRAS), color = c.onSurfaceVariant)
                }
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
            a.grupos.filter { it.titulo != "Mensajería" }.forEach { g ->
                Text(g.titulo, style = MaterialTheme.typography.labelLarge, color = c.primary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp).semantics { heading() })
                g.alcanzan.take(MAX_VISIBLES).forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(p.nombre, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text((p.contenido.resumen() + "${precioTexto(p.precio)} CUP").joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = CIFRAS), color = c.onSurfaceVariant)
                        }
                        TextButton(onClick = { comprar(p) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Comprar") }
                    }
                }
                g.siguiente?.let { s ->
                    Text("Te faltan ${cupTexto(g.faltaCentimos!!)} para ${s.nombre} (${precioTexto(s.precio)} CUP).",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = CIFRAS), color = c.onSurfaceVariant)
                }
            }
            Text("Es una guía: el saldo puede haber cambiado desde la última consulta.", style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant)
        }
    }
}

private const val MAX_VISIBLES = 2
