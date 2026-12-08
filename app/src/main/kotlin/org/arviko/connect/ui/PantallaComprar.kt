package org.arviko.connect.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.catalog.Canal
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.catalog.CategoriaPlan
import org.arviko.connect.core.catalog.Contenido
import org.arviko.connect.core.catalog.Plan
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota

/** Filtros de la pantalla Comprar. */
enum class FiltroPlan(val titulo: String, val categorias: Set<CategoriaPlan>) {
    TODOS("Todos", CategoriaPlan.entries.toSet()),
    DATOS("Datos", setOf(CategoriaPlan.DATOS, CategoriaPlan.TODUS)),
    VOZ("Voz", setOf(CategoriaPlan.VOZ)),
    SMS("SMS", setOf(CategoriaPlan.SMS)),
    COMBINADOS("Combinados", setOf(CategoriaPlan.COMBINADO)),
    EXTRA("Extra", setOf(CategoriaPlan.EXTRA)),
    HOGAR("Hogar", setOf(CategoriaPlan.HOGAR, CategoriaPlan.NAUTA_PLUS)),
}

/** Nombre del canal oficial, solo en texto (sin logos). */
fun Canal.texto(): String = when (this) {
    Canal.USSD_133 -> "*133#"
    Canal.TRANSFERMOVIL -> "Transfermóvil"
    Canal.MITRANSFER -> "MiTransfer"
    Canal.ENZONA -> "EnZona"
    Canal.SERVICIOS_EN_LINEA -> "Servicios en Línea"
    Canal.PORTAL_NAUTA -> "Portal Nauta"
    Canal.OFICINA_COMERCIAL -> "Oficina comercial"
}

/** «2 GB · 15 min · 20 SMS». */
fun Contenido.resumen(): List<String> = buildList {
    datosMb?.let { add(if (it >= 1024) "${formatoGb(it)} GB" else "$it MB") }
    datosNacionalesMb?.let { add("${if (it >= 1024) "${formatoGb(it)} GB" else "$it MB"} nacionales") }
    vozMin?.let { add("$it min") }
    sms?.let { add("$it SMS") }
    horas?.let { add("$it h") }
    velocidadMbps?.let { add("${if (it % 1.0 == 0.0) it.toInt().toString() else it.toString().replace('.', ',')} Mbps") }
}

private fun formatoGb(mb: Long): String {
    val gb = mb / 1024.0
    return if (gb % 1.0 == 0.0) gb.toInt().toString() else "%.1f".format(gb).replace('.', ',')
}

/** Precio con coma decimal solo si hace falta: «120», «4,50». */
fun precioTexto(p: Double): String = if (p % 1.0 == 0.0) p.toLong().toString() else "%.2f".format(p).replace('.', ',')

/** «2026-12-08» → «08-12-2026». */
fun fechaCorta(iso: String): String = iso.split("-").reversed().joinToString("-")

@Composable
fun PantallaComprar(relleno: PaddingValues, modifier: Modifier = Modifier) {
    val catalogo = remember { CargadorCatalogo.incluido() }
    var filtro by rememberSaveable { mutableStateOf(FiltroPlan.TODOS) }
    val planes = remember(filtro) { catalogo.planes.filter { it.categoria in filtro.categorias } }
    val e = ConnectTheme.espaciado
    LazyColumn(modifier, contentPadding = relleno, verticalArrangement = Arrangement.spacedBy(e.s)) {
        item { Column {
            Encabezado("Comprar planes", subtitulo = "Revisado el ${fechaCorta(catalogo.revisado)}")
            Text("ARVIKO no vende nada: te lleva al canal oficial y allí compras tú.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = e.s), horizontalArrangement = Arrangement.spacedBy(e.s)) {
                FiltroPlan.entries.forEach { f ->
                    FilterChip(selected = f == filtro, onClick = { filtro = f }, label = { Text(f.titulo) },
                        modifier = Modifier.heightIn(min = 40.dp))
                }
            }
        } }
        if (planes.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(e.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                Mascota(EstadoMascota.VACIO, tamano = 96.dp)
                Text("No hay planes de este tipo en el catálogo.", style = MaterialTheme.typography.bodyLarge)
            }
        }
        items(planes, key = { it.id }) { TarjetaPlan(it) }
        item { AvisoEjemplo() }
    }
}

@Composable
private fun TarjetaPlan(plan: Plan) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(e.l), verticalArrangement = Arrangement.spacedBy(e.s)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(plan.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(precioTexto(plan.precio), style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = CIFRAS),
                        fontWeight = FontWeight.Bold)
                    Text(plan.moneda.name, style = MaterialTheme.typography.labelMedium, color = c.secondary, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.contenido.resumen().forEach { Etiqueta(it, c.primaryContainer, c.onPrimaryContainer) }
                Etiqueta(plan.vigenciaDias?.let { "$it días" } ?: "Vigencia: consulta ETECSA", c.surfaceContainerHighest, c.onSurfaceVariant)
            }
            plan.contenido.nota?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            val principal = plan.canales.first()
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (principal == Canal.USSD_133) "Comprar con *133#" else "Ir a ${principal.texto()}")
            }
            val otros = plan.canales.drop(1)
            if (otros.isNotEmpty()) Text("También en: ${otros.joinToString(", ") { it.texto() }}",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}
