package org.arviko.connect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos

/** Inicio: una tarjeta por SIM, accesos rápidos y la sesión Nauta. */
@Composable
fun PantallaInicio(modifier: Modifier = Modifier) {
    val e = ConnectTheme.espaciado
    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado("Tus líneas", subtitulo = "ARVIKO Connect", mascota = EstadoMascota.EXITO)
        DatosEjemplo.sims.forEachIndexed { i, sim -> TarjetaSim(sim, Modifier.aparecer(i)) }
        Text("Accesos rápidos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = e.s).aparecer(2))
        AccesosRapidos(Modifier.aparecer(3))
        TarjetaNauta(DatosEjemplo.nauta, Modifier.aparecer(4))
        AvisoEjemplo()
    }
}

@Composable
private fun TarjetaSim(sim: SimEjemplo, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val estado = ConnectTheme.estado
    Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(ConnectTheme.espaciado.l), verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Etiqueta("SIM ${sim.ranura} · ${sim.nombre}", c.primaryContainer, c.onPrimaryContainer)
                Spacer(Modifier.weight(1f))
                // La antigüedad del dato: si es vieja, en color de aviso.
                Etiqueta(sim.actualizado, if (sim.antigua) estado.avisoFondo else c.surfaceContainerHighest,
                    if (sim.antigua) estado.aviso else c.onSurfaceVariant, Iconos.Reloj)
            }
            Text(sim.numeroOculto, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text("Saldo", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Row(verticalAlignment = Alignment.Bottom) {
                    CifraAnimada(sim.saldoCup, MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = CIFRAS), FontWeight.Bold)
                    Text(" CUP", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
                MiniDato("Bono", sim.bono ?: "Sin bono", sim.bonoVence?.let { "vence el $it" }, Modifier.weight(1f))
                MiniDato("Datos", sim.datos ?: "—", sim.datosVence?.let { "vence el $it" }, Modifier.weight(1f))
            }
            Surface(color = c.secondaryContainer, contentColor = c.onSecondaryContainer, shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Iconos.Recargar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Recarga: te quedan ${sim.recargaRestanteCup} CUP hasta el ${sim.recargaHasta} (estimado)",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun MiniDato(titulo: String, valor: String, detalle: String?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.surfaceContainerHigh, shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
            Text(titulo, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(valor, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.SemiBold)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

private data class Acceso(val titulo: String, val detalle: String?, val icono: ImageVector)

private val ACCESOS = listOf(
    Acceso("Saldo", null, Iconos.Saldo),
    Acceso("Bono", null, Iconos.Bono),
    Acceso("Datos", null, Iconos.Datos),
    Acceso("Transferir", null, Iconos.Transferir),
    Acceso("Recargar", null, Iconos.Recargar),
    Acceso("Llamar", null, Iconos.Llamar),
    Acceso("*99", "Cobro revertido", Iconos.Asterisco),
    Acceso("Número privado", "#31#", Iconos.Oculto),
    Acceso("Comprar", "*133#", Iconos.Comprar),
)

@Composable
private fun AccesosRapidos(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
        ACCESOS.chunked(3).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
                fila.forEach { a ->
                    // De momento no hace nada: la lógica USSD llega en la etapa siguiente.
                    val toque = remember { MutableInteractionSource() }
                    Surface(onClick = {}, shape = RoundedCornerShape(20.dp), color = c.surfaceContainer, interactionSource = toque,
                        modifier = Modifier.weight(1f).heightIn(min = 96.dp).rebote(toque)) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconoEnCaja(a.icono, c.primaryContainer, c.onPrimaryContainer, 40.dp)
                            Text(a.titulo, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                            if (a.detalle != null) Text(a.detalle, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaNauta(s: SesionNautaEjemplo, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Bloque("Sesión Nauta abierta", Iconos.Wifi, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
            Text(s.cuenta, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Row {
                Column(Modifier.weight(1f)) {
                    Text("Tiempo usado", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(s.usado, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("Te queda (estimado)", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(s.restante, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS), color = c.secondary)
                }
            }
            LinearProgressIndicator(progress = { s.proporcionUsada }, modifier = Modifier.fillMaxWidth(),
                color = c.secondary, trackColor = c.surfaceContainerHighest)
            OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Cerrar sesión", color = c.error)
            }
        }
    }
}
