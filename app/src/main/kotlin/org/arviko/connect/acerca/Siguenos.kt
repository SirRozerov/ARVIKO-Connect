package org.arviko.connect.acerca

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Alignment
import org.arviko.connect.ui.BotonPrincipal
import androidx.compose.material3.OutlinedButton
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.arviko.connect.BuildConfig
import org.arviko.connect.ui.Bloque
import org.arviko.connect.core.designsystem.Iconos

private fun abrirWeb(c: Context, url: String) {
    org.arviko.connect.telefonia.abrirSeguro(c, Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Instala un navegador para abrir este enlace.")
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
    val col = MaterialTheme.colorScheme
    // Como en ARVIKO Shop: tarjeta con degradado azul, la mascota al lado y un botón grande que «respira».
    // Azul de marca a turquesa oscuro, como la tarjeta de ARVIKO Shop.
    val degradado = androidx.compose.ui.graphics.Brush.linearGradient(listOf(
        androidx.compose.ui.graphics.Color(0xFF0B3FA8), androidx.compose.ui.graphics.Color(0xFF0A4D5C)))
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    val respira = if (quieta || buscando) 1f else androidx.compose.animation.core.rememberInfiniteTransition(label = "respira").animateFloat(1f, 1.03f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100), androidx.compose.animation.core.RepeatMode.Reverse), label = "boton").value
    androidx.compose.material3.Surface(color = col.surfaceContainerHigh, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(Modifier.background(degradado).destellos().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                org.arviko.connect.core.designsystem.Mascota(when {
                    buscando -> org.arviko.connect.core.designsystem.EstadoMascota.CARGANDO
                    resultado is EstadoActualizacion.Nueva || resultado == EstadoActualizacion.AlDia -> org.arviko.connect.core.designsystem.EstadoMascota.EXITO
                    resultado is EstadoActualizacion.NoSePudo -> org.arviko.connect.core.designsystem.EstadoMascota.ERROR
                    else -> org.arviko.connect.core.designsystem.EstadoMascota.VACIO
                }, tamano = 72.dp)
                androidx.compose.foundation.layout.Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("ARVIKO Connect", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color.White)
                    Text("Versión ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.ui.graphics.Color(0xFFD3DEFF))
                    Text(when {
                        buscando -> "Estoy mirando si hay algo nuevo…"
                        resultado is EstadoActualizacion.Nueva -> "¡Tengo novedades para ti!"
                        resultado == EstadoActualizacion.AlDia -> "¡Estás al día!"
                        resultado == EstadoActualizacion.SinPublicar -> "Aún no hay versiones publicadas."
                        resultado is EstadoActualizacion.NoSePudo -> "Hoy no pude mirar. Prueba otra vez."
                        else -> "¿Quieres ver si hay una versión nueva? Tus datos siempre se quedan."
                    }, style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color(0xFF5EF0E6), modifier = Modifier.padding(top = 4.dp))
                }
            }
            BotonPrincipal(onClick = { buscando = true; alcance.launch { resultado = buscar().also { r -> if (r is EstadoActualizacion.Nueva) VersionNueva.guardar(c, r.v) }; buscando = false } }, enabled = !buscando,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).graphicsLayer { scaleX = respira; scaleY = respira }) {
                if (buscando) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else androidx.compose.material3.Icon(Iconos.Importar, null, Modifier.size(20.dp))
                Text(if (buscando) "  Comprobando…" else "  Buscar actualizaciones")
            }
            when (val r = resultado) {
                EstadoActualizacion.AlDia -> Text("Tienes la última versión.", color = androidx.compose.ui.graphics.Color(0xFF5EF0E6))
                is EstadoActualizacion.NoSePudo -> Text("No se pudo comprobar: ${r.motivo}.", color = androidx.compose.ui.graphics.Color(0xFFFFB4AB))
                is EstadoActualizacion.Nueva -> AlertDialog(
                    onDismissRequest = { resultado = null },
                    title = { Text("Versión ${r.v.nombre} disponible") },
                    text = { Text(r.v.notas.ifBlank { "Hay una versión nueva de ARVIKO Connect." } +
                        "\n\nSe abrirá la descarga en tu navegador; Android te pedirá permiso para instalarla. Tus datos se quedan.") },
                    confirmButton = { BotonPrincipal(onClick = { abrirWeb(c, r.v.url); resultado = null }) { Text("Descargar") } },
                    dismissButton = { TextButton(onClick = { resultado = null }) { Text("Ahora no") } },
                )
                else -> {}
            }
        }
    }
}

@Composable
fun AjustesAvisoVersion() {
    val c = LocalContext.current
    var aviso by remember { mutableStateOf(AvisoVersion.activo(c)) }
    var soloWifi by remember { mutableStateOf(AvisoVersion.soloWifi(c)) }
    var horas by remember { mutableStateOf(AvisoVersion.horas(c)) }
    FilaInterruptor("Avisarme de versiones nuevas", "Mira la web de ARVIKO cada $horas h; no envía datos tuyos.", aviso) {
        aviso = it; AvisoVersion.guardar(c, it, soloWifi, horas)
    }
    if (aviso) {
        Text("Cada", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).androidx_grupo(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvisoVersion.OPCIONES_HORAS.forEach { h ->
                androidx.compose.material3.FilterChip(selected = h == horas, onClick = { horas = h; AvisoVersion.guardar(c, aviso, soloWifi, h) },
                    label = { Text("$h h") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
            }
        }
        FilaInterruptor("Solo con Wi-Fi", "Para no gastar datos móviles.", soloWifi) {
            soloWifi = it; AvisoVersion.guardar(c, aviso, it, horas)
        }
    }
}

private fun Modifier.androidx_grupo() = this.then(Modifier.semantics { contentDescription = "Cada cuántas horas mirar" })

/** Redes y web del proyecto ARVIKO: solo abren el navegador o la app de cada red. */
@Composable
fun BloqueSiguenos(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    Bloque("Síguenos", Iconos.Estrella, modifier) {
        Text("Novedades, consejos y avisos de ARVIKO Connect.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Con letra muy grande, un botón por fila: dos juntos cortaban «Instagram».
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 1 else 2) {
            FilledTonalButton(onClick = { abrirWeb(c, Enlaces.INSTAGRAM) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                androidx.compose.material3.Icon(Iconos.Instagram, null, Modifier.size(18.dp)); Text("  Instagram", maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize, stepSize = 0.5.sp))
            }
            FilledTonalButton(onClick = { abrirWeb(c, Enlaces.WHATSAPP) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                androidx.compose.material3.Icon(Iconos.Whatsapp, null, Modifier.size(18.dp)); Text("  Canal", maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize, stepSize = 0.5.sp))
            }
        }
        FilledTonalButton(onClick = { abrirWeb(c, Enlaces.WEB) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)) {
            androidx.compose.material3.Icon(Iconos.Web, null, Modifier.size(18.dp)); Text("  Página web")
        }
        // Mientras el código de Connect sea privado, lleva al perfil de GitHub (Enlaces.GITHUB).
        OutlinedButton(onClick = { abrirWeb(c, Enlaces.GITHUB) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)) {
            androidx.compose.material3.Icon(Iconos.Github, null, Modifier.size(18.dp)); Text("  Código en GitHub")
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
fun cuerpoCorreo(versionApp: String, android: Int, modelo: String? = null, registro: List<String>? = null) = buildString {
    append("Cuéntanos qué pasó o qué te gustaría:\n\n\n---\nARVIKO Connect $versionApp · Android $android")
    modelo?.let { append(" · $it") }
    append("\n(No pongas contraseñas ni tu PIN.)")
    // El registro ya viene tapado (números, PIN y códigos de tarjeta con •); igual se vuelve a tapar por si acaso.
    if (!registro.isNullOrEmpty()) {
        append("\n\nRegistro técnico (últimas ${registro.size} líneas, datos personales tapados):\n")
        registro.forEach { append(tapadoDeNuevo(it)).append('\n') }
    }
}

/** Segunda capa: cualquier código *234*… o *662*… o número de 8 cifras que quedara, se tapa. */
internal fun tapadoDeNuevo(linea: String): String =
    Regex("""[*#][0-9*#]{3,}#?""").replace(linea) { org.arviko.connect.telefonia.RegistroTecnico.tapar(it.value) }
        .replace(Regex("""(?<![0-9•])[56]\d{7}(?![0-9])"""), "5•••••••")

/** Reportar un fallo o sugerir: abre la app de correo con el texto a la vista; no se adjunta nada solo. */
@Composable
fun BloqueReportar(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    Bloque("Reportar un fallo o sugerir", Iconos.Info, modifier) {
        Text("Se abre tu app de correo con el mensaje a la vista: lo revisas y tú decides si lo envías. ARVIKO no envía nada solo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // El registro técnico solo va si la persona lo marca; lo ve completo en su app de correo antes de enviar.
        var conRegistro by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(conRegistro, role = androidx.compose.ui.semantics.Role.Checkbox) { conRegistro = it },
            verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(conRegistro, onCheckedChange = null)
            Text("Añadir el registro técnico (con números y claves tapados)", style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp))
        }
        BotonPrincipal(onClick = {
            org.arviko.connect.telefonia.RegistroTecnico.iniciar(c)
            val registro = if (conRegistro) org.arviko.connect.telefonia.RegistroTecnico.lineas().takeLast(30) else null
            val modelo = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(CORREO))
                .putExtra(Intent.EXTRA_SUBJECT, "ARVIKO Connect ${BuildConfig.VERSION_NAME}: fallo o sugerencia")
                .putExtra(Intent.EXTRA_TEXT, cuerpoCorreo(BuildConfig.VERSION_NAME, android.os.Build.VERSION.SDK_INT, modelo, registro))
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
            "Sin anuncios, sin rastreadores, sin cuentas. ARVIKO no lee tus SMS.",
            "Con bloqueo activo, la app no sale en capturas ni en las apps recientes.",
        ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
fun BotonesLegales(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    androidx.compose.foundation.layout.Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { abrirWeb(c, Enlaces.PRIVACIDAD) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Privacidad") }
        OutlinedButton(onClick = { abrirWeb(c, Enlaces.TERMINOS) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Términos") }
    }
}

private fun Modifier.destellos() = this.drawBehind {
    val puntos = listOf(0.12f to 0.18f, 0.86f to 0.14f, 0.72f to 0.62f, 0.32f to 0.82f, 0.93f to 0.88f, 0.52f to 0.30f)
    puntos.forEachIndexed { i, (x, y) ->
        drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = if (i % 2 == 0) 0.10f else 0.06f),
            radius = (if (i % 3 == 0) 3f else 2f) * density, center = androidx.compose.ui.geometry.Offset(size.width * x, size.height * y))
    }
}
