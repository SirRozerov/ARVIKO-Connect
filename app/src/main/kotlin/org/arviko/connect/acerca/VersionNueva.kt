package org.arviko.connect.acerca

import org.arviko.connect.ui.pulsable
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.arviko.connect.BuildConfig

/**
 * Versión nueva vista al abrir la app, por el aviso periódico o por el botón. Como ARVIKO Shop: la tarjeta de Inicio
 * lleva a la web de ARVIKO para descargar. Al abrir se pregunta como mucho cada [HORAS_ENTRE_APERTURAS] h y solo con internet.
 */
object VersionNueva {
    const val HORAS_ENTRE_APERTURAS = 3
    private const val ARCHIVO = "version_nueva"
    var cambios by mutableIntStateOf(0)
        private set

    private fun prefs(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun tocaMirar(ultimaMs: Long, ahora: Long) = ultimaMs <= 0 || ahora < ultimaMs || ahora - ultimaMs >= HORAS_ENTRE_APERTURAS * 3_600_000L

    fun guardar(c: Context, v: VersionPublicada) {
        prefs(c).edit().putInt("codigo", v.codigo).putString("nombre", v.nombre).putString("url", v.url).apply()
        cambios++
    }

    /** La que hay que enseñar: más nueva que la instalada y no descartada con «Ahora no». */
    fun pendiente(c: Context, instalada: Int = BuildConfig.VERSION_CODE): Pair<String, String>? {
        val p = prefs(c)
        val codigo = p.getInt("codigo", 0)
        if (codigo <= instalada || codigo <= p.getInt("descartada", 0)) return null
        val url = p.getString("url", null)?.takeIf(Actualizacion::enlaceSeguro) ?: return null
        return (p.getString("nombre", null) ?: return null) to url
    }

    fun descartar(c: Context) { prefs(c).edit().putInt("descartada", prefs(c).getInt("codigo", 0)).apply(); cambios++ }

    suspend fun alAbrir(c: Context, ahora: Long = System.currentTimeMillis(), hayInternet: Boolean,
                        buscar: suspend () -> EstadoActualizacion = { Actualizacion.buscar(BuildConfig.URL_VERSION, BuildConfig.VERSION_CODE) }) {
        if (!AvisoVersion.activo(c) || BuildConfig.URL_VERSION.isBlank() || !hayInternet) return
        if (!tocaMirar(prefs(c).getLong("ultima_ms", 0L), ahora)) return
        prefs(c).edit().putLong("ultima_ms", ahora).apply()
        (buscar() as? EstadoActualizacion.Nueva)?.let { guardar(c, it.v) }
    }

    fun borrar(c: Context) = prefs(c).edit().clear().apply()
}

@androidx.compose.runtime.Composable
fun TarjetaVersionNueva(modifier: Modifier = Modifier) {
    val c = androidx.compose.ui.platform.LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = VersionNueva.cambios
    val (nombre, url) = VersionNueva.pendiente(c) ?: return
    val col = androidx.compose.material3.MaterialTheme.colorScheme
    androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), color = col.primaryContainer,
        contentColor = col.onPrimaryContainer, modifier = modifier.fillMaxWidth().testTag("version-nueva")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Text("Hay una versión nueva: $nombre", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            androidx.compose.material3.Text("Se descarga desde la web de ARVIKO. Al instalarla encima, tus datos se quedan.",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                org.arviko.connect.ui.BotonPrincipal(onClick = {
                    org.arviko.connect.telefonia.abrirSeguro(c, android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
                        "Instala un navegador para abrir este enlace.")
                }, modifier = Modifier.heightIn(min = 48.dp)) { androidx.compose.material3.Text("Descargar") }
                androidx.compose.material3.TextButton(onClick = { VersionNueva.descartar(c) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) {
                    androidx.compose.material3.Text("Ahora no")
                }
            }
        }
    }
}
