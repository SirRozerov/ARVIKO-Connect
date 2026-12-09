package org.arviko.connect.acerca

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.arviko.connect.BuildConfig
import org.arviko.connect.ui.Bloque
import org.arviko.connect.core.designsystem.Iconos

private fun abrirWeb(c: Context, url: String) {
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(c, "No hay navegador para abrir el enlace.", Toast.LENGTH_LONG).show() }
}

/** Versión instalada y «Buscar actualización» (solo al tocar). */
@Composable
fun BloqueActualizacion(modifier: Modifier = Modifier, buscar: suspend () -> EstadoActualizacion = {
    Actualizacion.buscar(BuildConfig.URL_VERSION, BuildConfig.VERSION_CODE)
}) {
    val c = LocalContext.current
    val alcance = rememberCoroutineScope()
    var buscando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<EstadoActualizacion?>(null) }
    Bloque("Actualizaciones", Iconos.Reloj, modifier) {
        Text("Tienes la versión ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
        Text("Se consultará la web de ARVIKO; no se envía ningún dato tuyo.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { buscando = true; alcance.launch { resultado = buscar(); buscando = false } }, enabled = !buscando,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) {
            Text(if (buscando) "Buscando…" else "Buscar actualización")
        }
        when (val r = resultado) {
            EstadoActualizacion.AlDia -> Text("Tienes la última versión.", color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp))
            EstadoActualizacion.SinPublicar -> Text("Aún no hay actualizaciones publicadas.", modifier = Modifier.padding(top = 6.dp))
            is EstadoActualizacion.NoSePudo -> Text("No se pudo comprobar: ${r.motivo}.", color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp))
            is EstadoActualizacion.Nueva -> AlertDialog(
                onDismissRequest = { resultado = null },
                title = { Text("Versión ${r.v.nombre} disponible") },
                text = { Text(r.v.notas.ifBlank { "Hay una versión nueva de ARVIKO Connect." } +
                    "\n\nSe abrirá la descarga en tu navegador; Android te pedirá permiso para instalarla.") },
                confirmButton = { Button(onClick = { abrirWeb(c, r.v.url); resultado = null }) { Text("Descargar") } },
                dismissButton = { TextButton(onClick = { resultado = null }) { Text("Ahora no") } },
            )
            null -> {}
        }
    }
}

/** Redes y web del proyecto ARVIKO: solo abren el navegador o la app de cada red. */
@Composable
fun BloqueSiguenos(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    Bloque("Síguenos", Iconos.Estrella, modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { abrirWeb(c, Enlaces.INSTAGRAM) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Instagram") }
            FilledTonalButton(onClick = { abrirWeb(c, Enlaces.WHATSAPP) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("WhatsApp") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { abrirWeb(c, Enlaces.WEB) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Web") }
            FilledTonalButton(onClick = { abrirWeb(c, Enlaces.GITHUB) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("GitHub") }
        }
    }
}
