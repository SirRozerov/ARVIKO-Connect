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
import androidx.compose.foundation.selection.toggleable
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
        var aviso by remember { mutableStateOf(AvisoVersion.activo(c)) }
        var soloWifi by remember { mutableStateOf(AvisoVersion.soloWifi(c)) }
        FilaInterruptor("Avisarme de versiones nuevas", "Consulta la web de ARVIKO cada 6 h; no envía datos tuyos.", aviso) {
            aviso = it; AvisoVersion.guardar(c, it, soloWifi)
        }
        if (aviso) FilaInterruptor("Solo con Wi-Fi", "Para no gastar datos móviles.", soloWifi) {
            soloWifi = it; AvisoVersion.guardar(c, aviso, it)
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

@Composable
private fun FilaInterruptor(titulo: String, detalle: String, valor: Boolean, cambiar: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp)
        .toggleable(valor, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = cambiar), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.Switch(valor, onCheckedChange = null)
    }
}


/** Correo del proyecto para fallos e ideas (el mismo que ARVIKO Shop). */
const val CORREO = "arviko.app@gmail.com"
/** Incidencias en GitHub: null mientras el repositorio de Connect sea privado (el botón no sale). */
val GITHUB_INCIDENCIAS: String? = null

/** Texto del correo: solo versión de la app y de Android; la persona lo ve y lo cambia antes de enviar. */
fun cuerpoCorreo(versionApp: String, android: Int) =
    "Cuéntanos qué pasó o qué te gustaría:\n\n\n---\nARVIKO Connect $versionApp · Android $android\n(No pongas contraseñas ni tu PIN.)"

/** Reportar un fallo o sugerir: abre la app de correo con el texto a la vista; no se adjunta nada solo. */
@Composable
fun BloqueReportar(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    Bloque("Reportar un fallo o sugerir", Iconos.Info, modifier) {
        Text("Se abre tu app de correo con el mensaje a la vista: tú decides qué envías. No se adjunta nada.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(CORREO))
                .putExtra(Intent.EXTRA_SUBJECT, "ARVIKO Connect ${BuildConfig.VERSION_NAME}: fallo o sugerencia")
                .putExtra(Intent.EXTRA_TEXT, cuerpoCorreo(BuildConfig.VERSION_NAME, android.os.Build.VERSION.SDK_INT))
            runCatching { c.startActivity(i) }.onFailure { Toast.makeText(c, "No hay app de correo. Escribe a $CORREO", Toast.LENGTH_LONG).show() }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) { Text("Escribir por correo") }
        Text(CORREO, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        GITHUB_INCIDENCIAS?.let { url ->
            androidx.compose.material3.OutlinedButton(onClick = { abrirWeb(c, url) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)) {
                Text("Reportar en GitHub (con cuenta)")
            }
        }
    }
}

/** Qué guarda ARVIKO Connect, dónde y a qué se conecta. */
@Composable
fun BloquePrivacidad(modifier: Modifier = Modifier) {
    Bloque("Privacidad", Iconos.Candado, modifier) {
        listOf(
            "Todo se guarda solo en este teléfono: consultas, historial, favoritos y cuentas Nauta (las contraseñas, cifradas).",
            "Tu PIN de transferencia y el código de recarga nunca se guardan.",
            "ARVIKO solo se conecta a: ETECSA por USSD (las consultas y compras que tú pides), al portal Nauta secure.etecsa.net (al autenticar) y a la web de ARVIKO para ver si hay versión nueva, sin datos tuyos.",
            "Sin anuncios, sin rastreadores, sin cuentas. Los SMS solo se leen si tú lo pides, y solo los de ETECSA.",
            "Con bloqueo activo, la app no sale en capturas ni en las apps recientes.",
        ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
    }
}
