package org.arviko.connect.acerca

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Enlaces del proyecto ARVIKO (los mismos que ARVIKO Shop). Se abren en el navegador; ARVIKO no envía nada. */
object Enlaces {
    const val WEB = "https://arviko-app.github.io/"
    const val INSTAGRAM = "https://www.instagram.com/arviko.app"
    const val WHATSAPP = "https://whatsapp.com/channel/0029Vb9UwaRF6sn1kFGo6n2e"
    /** Perfil general (el repositorio de Connect aún es privado). */
    const val GITHUB = "https://github.com/SirRozerov"
    // Mismo esquema que Shop (/shop/privacidad.html). Las páginas de Connect aún no están publicadas en la web.
    const val PRIVACIDAD = "https://arviko-app.github.io/connect/privacidad.html"
    const val TERMINOS = "https://arviko-app.github.io/connect/terminos.html"
}

/** Versión publicada en la web de ARVIKO (archivo version.json). */
data class VersionPublicada(val codigo: Int, val nombre: String, val url: String, val notas: String, val sha256: String)

sealed interface EstadoActualizacion {
    data class Nueva(val v: VersionPublicada) : EstadoActualizacion
    data object AlDia : EstadoActualizacion
    data object SinPublicar : EstadoActualizacion
    data class NoSePudo(val motivo: String) : EstadoActualizacion
}

/**
 * «Buscar actualización»: SOLO al tocar el botón, nunca en segundo plano. Un GET por HTTPS al archivo
 * de versión de la web de ARVIKO, sin datos de la persona. No descarga ni instala nada: si hay versión
 * nueva, el enlace se abre en el navegador.
 */
object Actualizacion {
    const val MAX_RESPUESTA = 64 * 1024
    private val SHA = Regex("[0-9a-fA-F]{64}")

    /** Solo enlaces HTTPS de la web de ARVIKO o de los lanzamientos de GitHub del proyecto. */
    fun enlaceSeguro(url: String): Boolean {
        if (url.any { it.isWhitespace() } || ".." in url || '@' in url) return false
        return url.startsWith("https://arviko-app.github.io/") || url.startsWith("https://github.com/SirRozerov/")
    }

    fun interpretar(http: Int, cuerpo: String?, codigoInstalado: Int): EstadoActualizacion {
        if (http == 404) return EstadoActualizacion.SinPublicar
        if (http !in 200..299 || cuerpo == null) return EstadoActualizacion.NoSePudo("la web respondió algo inesperado ($http)")
        val j = runCatching { JSONObject(cuerpo) }.getOrNull() ?: return EstadoActualizacion.NoSePudo("el archivo de versión no se entiende")
        val codigo = j.optInt("versionCode", -1)
        val nombre = j.optString("versionName").take(40)
        val url = j.optString("url")
        val sha = j.optString("sha256").lowercase()
        if (codigo <= 0 || nombre.isBlank()) return EstadoActualizacion.NoSePudo("el archivo de versión está incompleto")
        if (codigo <= codigoInstalado) return EstadoActualizacion.AlDia
        if (!enlaceSeguro(url) || !SHA.matches(sha)) return EstadoActualizacion.NoSePudo("la versión publicada no trae un enlace seguro")
        return EstadoActualizacion.Nueva(VersionPublicada(codigo, nombre, url, j.optString("notas").take(2000), sha))
    }

    suspend fun buscar(urlVersion: String, codigoInstalado: Int): EstadoActualizacion = withContext(Dispatchers.IO) {
        if (!urlVersion.startsWith("https://")) return@withContext EstadoActualizacion.NoSePudo("dirección no segura")
        runCatching {
            val con = URL(urlVersion).openConnection() as HttpsURLConnection
            try {
                con.connectTimeout = 10_000; con.readTimeout = 10_000
                con.instanceFollowRedirects = false
                con.useCaches = false
                con.setRequestProperty("User-Agent", "ARVIKO-Connect")
                con.setRequestProperty("Accept", "application/json")
                val http = con.responseCode
                val cuerpo = if (http in 200..299) con.inputStream.use { ent ->
                    // Lectura con tope (readNBytes no existe antes de Android 13).
                    val salida = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (salida.size() <= MAX_RESPUESTA) {
                        val n = ent.read(buf); if (n < 0) break
                        salida.write(buf, 0, n)
                    }
                    if (salida.size() > MAX_RESPUESTA) null else salida.toString("UTF-8")
                } else null
                interpretar(http, cuerpo, codigoInstalado)
            } finally { con.disconnect() }
        }.getOrElse { EstadoActualizacion.NoSePudo("sin conexión con la web de ARVIKO") }
    }
}
