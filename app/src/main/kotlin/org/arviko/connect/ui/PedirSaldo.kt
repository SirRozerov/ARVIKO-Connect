package org.arviko.connect.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.LocalTraje
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.core.designsystem.fotograma
import java.io.File

/** Tu número para pedir saldo: lo escribe la persona y se queda solo en este teléfono. */
object NumeroPropio {
    const val ARCHIVO = "pedir_saldo"
    private const val CLAVE = "numero"

    fun leer(c: Context): String? = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString(CLAVE, null)
    fun guardar(c: Context, n: String) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().putString(CLAVE, n).apply()
    fun olvidar(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().remove(CLAVE).apply()

    /** «+53 5 123 4567» → «51234567»; null si no es un móvil cubano. */
    fun normalizar(texto: String): String? {
        val d = texto.filter(Char::isDigit).let { if (it.length == 10 && it.startsWith("53")) it.drop(2) else it }
        return d.takeIf { Regex("[56]\\d{7}").matches(it) }
    }
}

fun mensajePedirSaldo(numero: String) = "¡Hola! ¿Me pasas un poquito de saldo? Mi número es $numero. ¡Gracias! 💙"

/** Tarjeta 720×720 con ARVIKO pidiendo saldo: se dibuja aquí, sin red ni plantillas. */
fun tarjetaPedirSaldo(numero: String, traje: Traje): Bitmap {
    val lado = 720
    val bmp = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
    val lienzo = android.graphics.Canvas(bmp)
    lienzo.drawPaint(Paint().apply {
        shader = LinearGradient(0f, 0f, lado.toFloat(), lado.toFloat(), intArrayOf(0xFF0A6CFF.toInt(), 0xFF0743B8.toInt(), 0xFF020F4F.toInt()),
            null, Shader.TileMode.CLAMP)
    })
    val cara = Bitmap.createScaledBitmap(fotograma(EstadoMascota.GUINO, 2, traje).asAndroidBitmap(), 320, 320, false)
    lienzo.drawBitmap(cara, (lado - 320) / 2f, 70f, null)
    val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textAlign = Paint.Align.CENTER }
    texto.typeface = Typeface.DEFAULT_BOLD; texto.textSize = 56f
    lienzo.drawText("¿Me pasas saldo?", lado / 2f, 470f, texto)
    texto.textSize = 72f
    lienzo.drawText(numero.chunked(4).joinToString(" "), lado / 2f, 570f, texto)
    texto.typeface = Typeface.DEFAULT; texto.textSize = 30f; texto.color = 0xFFD3DEFF.toInt()
    lienzo.drawText("ARVIKO Connect", lado / 2f, 670f, texto)
    return bmp
}

fun imagenComprobante(comp: Comprobante, traje: Traje, zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): Bitmap {
    val ancho = 720; val alto = 900
    val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
    val lienzo = android.graphics.Canvas(bmp)
    lienzo.drawPaint(Paint().apply {
        shader = LinearGradient(0f, 0f, ancho.toFloat(), alto.toFloat(), intArrayOf(0xFF0A6CFF.toInt(), 0xFF0743B8.toInt(), 0xFF020F4F.toInt()),
            null, Shader.TileMode.CLAMP)
    })
    val cara = Bitmap.createScaledBitmap(fotograma(EstadoMascota.CELEBRA, 0, traje).asAndroidBitmap(), 240, 240, false)
    lienzo.drawBitmap(cara, (ancho - 240) / 2f, 60f, null)
    val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textAlign = Paint.Align.CENTER }
    texto.typeface = Typeface.DEFAULT_BOLD; texto.textSize = 48f
    lienzo.drawText("Transferencia enviada", ancho / 2f, 380f, texto)
    texto.textSize = 110f
    lienzo.drawText("${cantidadTexto(comp.montoCentimos / 100.0)} CUP", ancho / 2f, 520f, texto)
    texto.typeface = Typeface.DEFAULT; texto.textSize = 44f
    lienzo.drawText("a ${comp.destinoOculto}", ancho / 2f, 600f, texto)
    texto.textSize = 34f; texto.color = 0xFFD3DEFF.toInt()
    val f = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", java.util.Locale.forLanguageTag("es"))
    lienzo.drawText(f.format(java.time.Instant.ofEpochMilli(comp.cuandoMs).atZone(zona)), ancho / 2f, 670f, texto)
    texto.textSize = 26f
    lienzo.drawText("Según la respuesta de ETECSA. No es un documento oficial.", ancho / 2f, 790f, texto)
    texto.typeface = Typeface.DEFAULT_BOLD; texto.textSize = 30f; texto.color = android.graphics.Color.WHITE
    lienzo.drawText("ARVIKO Connect", ancho / 2f, 850f, texto)
    return bmp
}

internal fun compartirComprobante(c: Context, comp: Comprobante, traje: Traje): Intent {
    val carpeta = File(c.cacheDir, "compartir").apply { mkdirs() }
    val archivo = File(carpeta, "comprobante.png")
    archivo.outputStream().use { imagenComprobante(comp, traje).compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.archivos", archivo)
    val envio = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, "Te transferí ${cantidadTexto(comp.montoCentimos / 100.0)} CUP.")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    envio.clipData = android.content.ClipData.newRawUri(null, uri)
    return Intent.createChooser(envio, "Compartir comprobante con…")
}

private fun prepararEnvio(c: Context, numero: String, conImagen: Boolean, traje: Traje): Intent {
    val envio = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, mensajePedirSaldo(numero))
    if (conImagen) {
        val carpeta = File(c.cacheDir, "compartir").apply { mkdirs() }
        val archivo = File(carpeta, "pedir-saldo.png")
        archivo.outputStream().use { tarjetaPedirSaldo(numero, traje).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.archivos", archivo)
        envio.setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        envio.clipData = android.content.ClipData.newRawUri(null, uri)
    } else envio.setType("text/plain")
    return Intent.createChooser(envio, "Pedir saldo con…")
}

@Composable
fun HojaPedirSaldo() {
    val c = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val traje = LocalTraje.current
    val alcance = rememberCoroutineScope()
    var guardado by remember { mutableStateOf(NumeroPropio.leer(c)) }
    var escrito by rememberSaveable { mutableStateOf(guardado.orEmpty()) }
    var conImagen by rememberSaveable { mutableStateOf(true) }
    val numero = NumeroPropio.normalizar(escrito)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ARVIKO prepara el mensaje y eliges a quién mandarlo. No se envía nada solo.", style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant)
        OutlinedTextField(escrito, { escrito = it.take(16) }, label = { Text("Tu número") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            isError = escrito.isNotBlank() && numero == null,
            supportingText = { Text(if (escrito.isNotBlank() && numero == null) "Escribe un móvil de 8 cifras (empieza por 5 o 6)." else "Se guarda solo en este teléfono.") },
            modifier = Modifier.fillMaxWidth().testTag("pedir-numero"))
        if (numero != null) Surface(color = cs.surfaceContainerHigh, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Text(mensajePedirSaldo(numero), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(conImagen, role = Role.Switch) { conImagen = it },
            verticalAlignment = Alignment.CenterVertically) {
            Mascota(EstadoMascota.GUINO, tamano = 40.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Añadir tarjeta de ARVIKO", style = MaterialTheme.typography.bodyLarge)
                Text("Una imagen con tu número", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Switch(conImagen, null)
        }
        BotonPrincipal(onClick = {
            val n = numero ?: return@BotonPrincipal
            if (n != guardado) { NumeroPropio.guardar(c, n); guardado = n }
            alcance.launch {
                // Si la imagen falla (sin espacio), se comparte al menos el texto.
                val envio = withContext(Dispatchers.IO) {
                    runCatching { prepararEnvio(c, n, conImagen, traje) }.getOrElse { prepararEnvio(c, n, false, traje) }
                }
                org.arviko.connect.telefonia.abrirSeguro(c, envio, "No hay apps para compartir.")
            }
        }, enabled = numero != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Compartir") }
        if (guardado != null) TextButton(onClick = { NumeroPropio.olvidar(c); guardado = null; escrito = "" },
            modifier = Modifier.heightIn(min = 48.dp)) { Text("Olvidar mi número") }
    }
}
