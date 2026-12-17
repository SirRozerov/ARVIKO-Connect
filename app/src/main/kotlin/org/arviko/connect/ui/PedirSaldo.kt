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

private fun fondoArviko(ancho: Int, alto: Int): Pair<Bitmap, android.graphics.Canvas> {
    val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
    val lienzo = android.graphics.Canvas(bmp)
    lienzo.drawPaint(Paint().apply {
        shader = LinearGradient(0f, 0f, ancho.toFloat(), alto.toFloat(), intArrayOf(0xFF0A6CFF.toInt(), 0xFF0743B8.toInt(), 0xFF020F4F.toInt()),
            null, Shader.TileMode.CLAMP)
    })
    return bmp to lienzo
}

private fun Paint.ajustar(texto: String, maximo: Float, ancho: Float) {
    textSize = maximo
    while (measureText(texto) > ancho && textSize > 20f) textSize -= 2f
}

/** ARVIKO grande arriba y «ARVIKO Connect» justo debajo (Roz, 11 dic 2026). Devuelve dónde sigue el texto. */
private fun cabecera(lienzo: android.graphics.Canvas, ancho: Int, lado: Int, expresion: Expresion, traje: Traje): Float {
    val cara = Bitmap.createScaledBitmap(fotograma(expresion.estado, expresion.fotograma, traje).asAndroidBitmap(), lado, lado, false)
    lienzo.drawBitmap(cara, (ancho - lado) / 2f, 60f, null)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = 40f; color = 0xFFD3DEFF.toInt(); letterSpacing = 0.04f
    }
    val y = 60f + lado + 52f
    lienzo.drawText("ARVIKO Connect", ancho / 2f, y, p)
    return y
}

/** Tarjeta para compartir: título, una cifra grande opcional y unas líneas pequeñas. Sin datos privados. */
fun tarjetaArviko(expresion: Expresion, traje: Traje, titulo: String, grande: String? = null, lineas: List<String> = emptyList()): Bitmap {
    val ancho = 720
    val alto = (720 + (lineas.size - 1).coerceAtLeast(0) * 50).coerceAtMost(1100)
    val (bmp, lienzo) = fondoArviko(ancho, alto)
    var y = cabecera(lienzo, ancho, 320, expresion, traje)
    val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    texto.ajustar(titulo, 56f, ancho - 80f)
    y += 88f; lienzo.drawText(titulo, ancho / 2f, y, texto)
    grande?.let { texto.ajustar(it, 72f, ancho - 80f); y += 100f; lienzo.drawText(it, ancho / 2f, y, texto) }
    texto.typeface = Typeface.DEFAULT; texto.color = 0xFFD3DEFF.toInt()
    lineas.forEach { texto.ajustar(it, 34f, ancho - 80f); y += 50f; lienzo.drawText(it, ancho / 2f, y, texto) }
    return bmp
}

fun tarjetaPedirSaldo(numero: String, traje: Traje, expresion: Expresion = Expresion(EstadoMascota.GUINO, 2)): Bitmap =
    tarjetaArviko(expresion, traje, "¿Me pasas saldo?", numero.chunked(4).joinToString(" "))

enum class Tarjeta(val titulo: String, val texto: String) {
    GRACIAS("¡Gracias por el saldo!", "¡Gracias por el saldo! Me salvaste el día."),
    REGALO("¡Un regalito para ti!", "¡Te mandé saldo de regalo!"),
    CUMPLE("¡Feliz cumpleaños!", "¡Feliz cumpleaños! Te mandé saldo de regalo."),
}

fun imagenTarjeta(t: Tarjeta, traje: Traje, expresion: Expresion, montoCentimos: Long? = null): Bitmap = when (t) {
    Tarjeta.GRACIAS -> tarjetaArviko(expresion, traje, t.titulo, lineas = listOf("Me salvaste el día"))
    Tarjeta.REGALO -> tarjetaArviko(expresion, traje, t.titulo, montoCentimos?.let { "${cantidadTexto(it / 100.0)} CUP" }, listOf("Te mandé saldo"))
    // Cumpleaños: siempre con gorro de fiesta, sea cual sea el traje elegido.
    Tarjeta.CUMPLE -> tarjetaArviko(expresion, Traje.GORRO_FIESTA, t.titulo, montoCentimos?.let { "${cantidadTexto(it / 100.0)} CUP" },
        listOf("de saldo de regalo para ti"))
}

fun imagenComprobante(comp: Comprobante, traje: Traje, zona: java.time.ZoneId = java.time.ZoneId.systemDefault(),
                      expresion: Expresion = Expresion(EstadoMascota.CELEBRA, 0)): Bitmap {
    val ancho = 720; val alto = 900
    val (bmp, lienzo) = fondoArviko(ancho, alto)
    var y = cabecera(lienzo, ancho, 240, expresion, traje)
    val texto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textAlign = Paint.Align.CENTER }
    texto.typeface = Typeface.DEFAULT_BOLD; texto.textSize = 48f
    y += 84f; lienzo.drawText("Transferencia enviada", ancho / 2f, y, texto)
    texto.ajustar("${cantidadTexto(comp.montoCentimos / 100.0)} CUP", 110f, ancho - 80f)
    y += 130f; lienzo.drawText("${cantidadTexto(comp.montoCentimos / 100.0)} CUP", ancho / 2f, y, texto)
    texto.typeface = Typeface.DEFAULT; texto.textSize = 44f
    y += 70f; lienzo.drawText("a ${comp.destinoOculto}", ancho / 2f, y, texto)
    texto.textSize = 34f; texto.color = 0xFFD3DEFF.toInt()
    val f = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", java.util.Locale.forLanguageTag("es"))
    y += 60f; lienzo.drawText(f.format(java.time.Instant.ofEpochMilli(comp.cuandoMs).atZone(zona)), ancho / 2f, y, texto)
    texto.textSize = 26f
    lienzo.drawText("Según la respuesta de ETECSA. No es un documento oficial.", ancho / 2f, alto - 50f, texto)
    return bmp
}

/** Guarda la imagen en la caché (se borra al abrir la app pasada una hora) y prepara el selector de Android. */
internal fun compartirImagen(c: Context, nombre: String, imagen: Bitmap, texto: String, titulo: String): Intent {
    val carpeta = File(c.cacheDir, "compartir").apply { mkdirs() }
    val archivo = File(carpeta, "$nombre.png")
    archivo.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = androidx.core.content.FileProvider.getUriForFile(c, "${c.packageName}.archivos", archivo)
    val envio = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, texto)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    envio.clipData = android.content.ClipData.newRawUri(null, uri)
    return Intent.createChooser(envio, titulo)
}

fun limpiarCompartidos(c: Context, ahora: Long = System.currentTimeMillis()) {
    File(c.cacheDir, "compartir").listFiles()?.filter { ahora - it.lastModified() > 3_600_000L }?.forEach { it.delete() }
}

internal fun compartirComprobante(c: Context, comp: Comprobante, traje: Traje): Intent =
    compartirImagen(c, "comprobante", imagenComprobante(comp, traje, expresion = Expresiones.siguiente(c, "enviar", Expresiones.ALEGRIA)),
        "Te transferí ${cantidadTexto(comp.montoCentimos / 100.0)} CUP.", "Compartir comprobante con…")

internal fun compartirTarjeta(c: Context, t: Tarjeta, traje: Traje, montoCentimos: Long? = null): Intent =
    compartirImagen(c, t.name.lowercase(), imagenTarjeta(t, traje, Expresiones.siguiente(c, "enviar", Expresiones.ALEGRIA), montoCentimos),
        t.texto, "Compartir con…")

private fun prepararEnvio(c: Context, numero: String, conImagen: Boolean, traje: Traje): Intent =
    if (conImagen) compartirImagen(c, "pedir-saldo", tarjetaPedirSaldo(numero, traje, Expresiones.siguiente(c, "pedir", Expresiones.PEDIR)),
        mensajePedirSaldo(numero), "Pedir saldo con…")
    else Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, mensajePedirSaldo(numero)), "Pedir saldo con…")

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
                if (conImagen) org.arviko.connect.datos.Logros.conseguir(c, org.arviko.connect.datos.Logro.MENSAJERO)
            }
        }, enabled = numero != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Compartir") }
        androidx.compose.material3.OutlinedButton(onClick = {
            alcance.launch {
                val envio = withContext(Dispatchers.IO) { runCatching { compartirTarjeta(c, Tarjeta.GRACIAS, traje) }.getOrNull() }
                if (envio == null) android.widget.Toast.makeText(c, "No se pudo preparar la imagen. Libera espacio y prueba otra vez.", android.widget.Toast.LENGTH_LONG).show()
                else { org.arviko.connect.telefonia.abrirSeguro(c, envio, "No hay apps para compartir."); org.arviko.connect.datos.Logros.conseguir(c, org.arviko.connect.datos.Logro.MENSAJERO) }
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dar-gracias").pulsable()) { Text("¿Ya te pasaron saldo? Da las gracias") }
        if (guardado != null) TextButton(onClick = { NumeroPropio.olvidar(c); guardado = null; escrito = "" },
            modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Olvidar mi número") }
    }
}
