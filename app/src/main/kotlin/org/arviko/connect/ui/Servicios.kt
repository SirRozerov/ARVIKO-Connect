package org.arviko.connect.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.Iconos

data class NumeroServicio(val nombre: String, val marcar: String, val mostrar: String, val gratis: Boolean, val fuente: String)

// Solo números con fuente oficial revisada (10 dic 2026; 114 y 140 el 16 dic 2026). Si se añade uno, poner su fuente.
val EMERGENCIAS = listOf(
    NumeroServicio("Ambulancia", "104", "104", true, FUENTE_EMBAJADA),
    NumeroServicio("Bomberos", "105", "105", true, FUENTE_EMBAJADA),
    NumeroServicio("Policía", "106", "106", true, FUENTE_EMBAJADA),
)
val NUMEROS_ETECSA = listOf(
    NumeroServicio("Información comercial y atención al cliente", "118", "118", false, FUENTE_ETECSA),
    NumeroServicio("Atención a clientes de telefonía móvil", "52642266", "5264 2266", false, FUENTE_ETECSA),
    NumeroServicio("Información a abonados de telefonía fija", "113", "113", false, FUENTE_ETECSA),
    NumeroServicio("Averías de telefonía fija", "114", "114", false, FUENTE_ETECSA),
    NumeroServicio("Intermediación para personas sordas o con baja audición", "140", "140", false, FUENTE_ETECSA),
    NumeroServicio("Nauta Hogar: averías y soporte técnico", "80043434", "800 43434 · opción 3", false, FUENTE_NAUTA_HOGAR),
)
private const val FUENTE_EMBAJADA = "https://www.exteriores.gob.es/Embajadas/lahabana/es/ViajarA/Paginas/Recomendaciones-de-viaje.aspx"
private const val FUENTE_ETECSA = "https://www.etecsa.cu/en/customer-care"
private const val FUENTE_NAUTA_HOGAR = "https://www.etecsa.cu/en/node/384"

@Composable
fun NumerosServicio() {
    val t = LocalTelefonia.current
    val c = LocalContext.current
    var confirmar by remember { mutableStateOf<NumeroServicio?>(null) }
    val llamar = { n: NumeroServicio ->
        if (t != null) t.llamar(n.marcar) else org.arviko.connect.telefonia.abrirMarcador(c, n.marcar)
    }
    Bloque("Emergencias", Iconos.Llamar) { Lista(EMERGENCIAS) { llamar(it) } }
    Bloque("ETECSA", Iconos.Llamar) { Lista(NUMEROS_ETECSA) { confirmar = it } }
    Text("Números de fuentes oficiales.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    confirmar?.let { n ->
        AlertDialog(onDismissRequest = { confirmar = null },
            title = { Text("¿Llamar al ${n.mostrar}?") },
            text = { Text("${n.nombre}. Puede tener costo según tu plan.") },
            confirmButton = { TextButton(onClick = { confirmar = null; llamar(n) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Llamar") } },
            dismissButton = { TextButton(onClick = { confirmar = null }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
    }
}

@Composable
private fun Lista(numeros: List<NumeroServicio>, alLlamar: (NumeroServicio) -> Unit) {
    val col = MaterialTheme.colorScheme
    numeros.forEachIndexed { i, n ->
        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp), color = col.outlineVariant)
        // Con letra muy grande el botón va debajo: al lado, el nombre se partía letra a letra.
        val apilar = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
        val texto: @Composable () -> Unit = {
            Text(n.nombre, style = MaterialTheme.typography.bodyLarge)
            Text(n.mostrar + if (n.gratis) " · sin costo" else "", style = MaterialTheme.typography.bodyMedium, color = col.onSurfaceVariant)
        }
        val boton: @Composable (Modifier) -> Unit = { m ->
            FilledTonalButton(onClick = { alLlamar(n) }, modifier = (m.heightIn(min = 48.dp)
                .semantics { contentDescription = "Llamar a ${n.nombre}, ${n.mostrar}" }).pulsable()) {
                Icon(Iconos.Llamar, null); Text("Llamar", Modifier.padding(start = 6.dp))
            }
        }
        if (apilar) Column(Modifier.fillMaxWidth()) { texto(); boton(Modifier.padding(top = 6.dp)) }
        else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { texto() }
            boton(Modifier)
        }
    }
}
