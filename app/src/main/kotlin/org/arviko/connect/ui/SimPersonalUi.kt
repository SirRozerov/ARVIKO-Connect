package org.arviko.connect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.arviko.connect.datos.SimsPersonales
import org.arviko.connect.telefonia.Sim

private val NOMBRES_COLORES = listOf("Cian", "Azul", "Verde", "Naranja", "Rosa", "Gris")

fun colorSim(indice: Int) = Color(SimsPersonales.COLORES[indice.coerceIn(SimsPersonales.COLORES.indices)])

@Composable
fun PuntoSim(sim: Sim?, tamano: Dp = 10.dp) {
    val c = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = SimsPersonales.version
    val propio = sim?.let { SimsPersonales.de(c, it.subId) } ?: return
    Box(Modifier.size(tamano).background(colorSim(propio.color), CircleShape))
}

/** Línea pequeña «SIM: Trabajo» con su color, para el historial y otras pantallas. */
@Composable
fun LineaSim(sim: Sim?, varias: Boolean, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = SimsPersonales.version
    if (sim == null || (!varias && SimsPersonales.de(c, sim.subId) == null)) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PuntoSim(sim)
        Text("De ${SimsPersonales.etiqueta(c, sim, varias)}", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DialogoNombreSim(sim: Sim, inicial: String = "", colorInicial: Int = 0, alCerrar: () -> Unit) {
    val c = LocalContext.current
    var nombre by remember { mutableStateOf(SimsPersonales.de(c, sim.subId)?.nombre ?: inicial) }
    var color by remember { mutableIntStateOf(SimsPersonales.de(c, sim.subId)?.color ?: colorInicial) }
    AlertDialog(onDismissRequest = alCerrar,
        title = { Text("Nombre y color de la SIM ${sim.ranura}") },
        text = {
            Column {
                Text("Solo se guarda en este teléfono. Sale en Inicio, en las compras y en el historial.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(nombre, { nombre = it.take(SimsPersonales.MAX_NOMBRE) }, singleLine = true,
                    label = { Text("Nombre (por ejemplo, Trabajo)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    SimsPersonales.COLORES.indices.forEach { i ->
                        val elegido = i == color
                        Box(Modifier.size(40.dp).clickable(role = Role.RadioButton) { color = i }
                            .semantics { contentDescription = NOMBRES_COLORES[i]; selected = elegido },
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (elegido) 32.dp else 26.dp).background(colorSim(i), CircleShape)
                                .then(if (elegido) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { SimsPersonales.poner(c, sim, nombre, color); alCerrar() },
            modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
}

/** Si en una ranura hay otra SIM distinta de la que tenía nombre, se ofrece ponerle el de antes o elegir otro. */
@Composable
fun AvisoSimCambiada(sim: Sim?) {
    val c = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = SimsPersonales.version
    val antes = sim?.let { SimsPersonales.cambiada(c, it) } ?: return
    var editar by remember(sim) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text("La SIM ${sim.ranura} cambió. ¿Le pones otra vez «${antes.nombre}»?", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { SimsPersonales.poner(c, sim, antes.nombre, antes.color) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Sí") }
            TextButton(onClick = { editar = true }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Otro nombre") }
            TextButton(onClick = { SimsPersonales.descartarCambio(c, sim) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("No") }
        }
    }
    if (editar) DialogoNombreSim(sim, antes.nombre, antes.color) { editar = false }
}
