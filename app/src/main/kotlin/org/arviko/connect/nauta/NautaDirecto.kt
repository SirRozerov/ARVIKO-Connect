package org.arviko.connect.nauta

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.arviko.connect.datos.CifradorAesGcm
import org.arviko.connect.datos.ClaveKeystore
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.RepositorioNauta
import org.arviko.connect.datos.Sellado
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.CharBuffer
import java.security.cert.CertificateException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/** Destino de una redirección, solo si es HTTPS a un host oficial y no hay bucle. Si no, error (no se sigue). */
internal fun siguienteRedireccion(actual: String, location: String?, saltos: Int): String {
    require(saltos < 5) { "Demasiadas redirecciones" }
    val destino = runCatching { URL(URL(actual), location ?: error("sin destino")).toString() }.getOrNull()
        ?: throw java.io.IOException("Redirección sin destino")
    if (!PortalNauta.oficial(destino)) throw java.io.IOException("Redirección a un sitio no oficial")
    return destino
}

/** Habla con el portal por la red Wi-Fi (no por los datos móviles), con la verificación TLS de Android. */
class TransporteWifi(private val red: Network) : Transporte {
    private val galletas = linkedMapOf<String, String>()

    private fun abrir(url: String): HttpsURLConnection {
        require(PortalNauta.oficial(url)) { "Dirección no oficial" }
        val con = red.openConnection(URL(url)) as? HttpsURLConnection ?: error("Solo HTTPS")
        // Sin TrustManager ni HostnameVerifier propios: los del sistema, estrictos.
        con.connectTimeout = 15_000; con.readTimeout = 20_000
        // Redirecciones a mano: solo se siguen a direcciones oficiales (ni galletas ni datos salen a otro sitio).
        con.instanceFollowRedirects = false
        con.useCaches = false
        con.setRequestProperty("Connection", "close")
        if (galletas.isNotEmpty()) con.setRequestProperty("Cookie", galletas.entries.joinToString("; ") { "${it.key}=${it.value}" })
        return con
    }

    private fun leer(con: HttpsURLConnection, saltos: Int = 0): Pagina = try {
        val codigo = con.responseCode
        if (codigo in 300..399) {
            con.headerFields["Set-Cookie"].orEmpty().forEach { g ->
                g.substringBefore(';').split('=', limit = 2).takeIf { it.size == 2 }?.let { (k, v) -> galletas[k.trim()] = v.trim() }
            }
            val destino = siguienteRedireccion(con.url.toString(), con.getHeaderField("Location"), saltos)
            con.disconnect()
            // Tras una redirección se pide con GET: el formulario (contraseña) nunca se reenvía.
            return leer(abrir(destino).apply { requestMethod = "GET" }, saltos + 1)
        }
        con.headerFields["Set-Cookie"].orEmpty().forEach { g ->
            g.substringBefore(';').split('=', limit = 2).takeIf { it.size == 2 }?.let { (k, v) -> galletas[k.trim()] = v.trim() }
        }
        val flujo = if (codigo >= 400) con.errorStream else con.inputStream
        val html = flujo?.use { s -> String(s.readNBytesSeguro(512 * 1024), Charsets.UTF_8) }.orEmpty()
        Pagina(con.url.toString(), html)
    } catch (e: Exception) {
        throw if (e.esDeCertificado()) CertificadoNoValido(e) else e
    } finally {
        con.disconnect()
    }

    override fun get(url: String): Pagina = leer(abrir(url).apply { requestMethod = "GET" })

    override fun post(url: String, campos: List<Pair<String, Any>>): Pagina {
        val cuerpo = codificar(campos)
        try {
            val con = abrir(url).apply {
                requestMethod = "POST"; doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setFixedLengthStreamingMode(cuerpo.size)
            }
            try { con.outputStream.use { it.write(cuerpo) } } catch (e: Exception) { con.disconnect(); throw if (e.esDeCertificado()) CertificadoNoValido(e) else e }
            return leer(con)
        } finally {
            cuerpo.fill(0)
        }
    }

    companion object {
        /** Formulario codificado sin pasar la contraseña por un String. */
        fun codificar(campos: List<Pair<String, Any>>): ByteArray {
            val out = ByteArrayOutputStream()
            fun bytes(v: Any): ByteArray = when (v) {
                is CharArray -> Charsets.UTF_8.encode(CharBuffer.wrap(v)).let { b -> ByteArray(b.remaining()).also { b.get(it); b.clear(); while (b.hasRemaining()) b.put(0) } }
                else -> v.toString().toByteArray(Charsets.UTF_8)
            }
            fun escribir(b: ByteArray) {
                b.forEach { x ->
                    val c = x.toInt() and 0xFF
                    when {
                        c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code || c in "-_.*".map { it.code } -> out.write(c)
                        c == ' '.code -> out.write('+'.code)
                        else -> { out.write('%'.code); "%02X".format(c).forEach { out.write(it.code) } }
                    }
                }
                b.fill(0)
            }
            campos.forEachIndexed { i, (k, v) ->
                if (i > 0) out.write('&'.code)
                escribir(k.toByteArray(Charsets.UTF_8)); out.write('='.code); escribir(bytes(v))
            }
            return out.toByteArray()
        }
    }
}

private fun java.io.InputStream.readNBytesSeguro(max: Int): ByteArray {
    val out = ByteArrayOutputStream(); val buf = ByteArray(8192)
    while (out.size() < max) { val n = read(buf); if (n < 0) break; out.write(buf, 0, minOf(n, max - out.size())) }
    return out.toByteArray()
}

private fun Throwable.esDeCertificado(): Boolean =
    generateSequence(this) { it.cause }.any { it is SSLHandshakeException || it is SSLPeerUnverifiedException || it is CertificateException }

/** Datos de la sesión abierta (para cerrarla luego, aunque se reinicie la app), cifrados con el almacén de claves. */
object SesionNauta {
    private const val AAD = "sesion_nauta_v1"
    private fun prefs(c: Context) = c.getSharedPreferences("sesion_nauta_directa", Context.MODE_PRIVATE)
    private val cifrador = CifradorAesGcm(ClaveKeystore::obtener)

    fun cuenta(c: Context): String? = prefs(c).getString("cuenta", null)
    fun alias(c: Context): String? = prefs(c).getString("alias", null)

    fun guardar(c: Context, cuenta: CuentaNauta, datos: DatosSesion?) {
        val e = prefs(c).edit().putString("cuenta", cuenta.id).putString("alias", cuenta.alias)
        if (datos != null) {
            val texto = (listOf(datos.urlCierre, datos.metodo) + datos.campos.flatMap { listOf(it.first, it.second) })
                .joinToString("\n") { it.replace("\\", "\\\\").replace("\n", "\\n") }.toCharArray()
            val s = cifrador.cifrar(texto, AAD); texto.fill('\u0000')
            e.putString("iv", Base64.encodeToString(s.iv, Base64.NO_WRAP)).putString("datos", Base64.encodeToString(s.datos, Base64.NO_WRAP))
        }
        e.apply()
    }

    fun leer(c: Context): DatosSesion? = runCatching {
        val p = prefs(c)
        val s = Sellado(Base64.decode(p.getString("iv", null) ?: return null, Base64.NO_WRAP), Base64.decode(p.getString("datos", null) ?: return null, Base64.NO_WRAP))
        val partes = String(cifrador.descifrar(s, AAD)).split("\n").map { it.replace("\\n", "\n").replace("\\\\", "\\") }
        DatosSesion(partes[0], partes[1], partes.drop(2).chunked(2).filter { it.size == 2 }.map { it[0] to it[1] })
    }.getOrNull()

    fun borrar(c: Context) = prefs(c).edit().clear().apply()

    /** Tiempo restante que dio el portal (segundos) y cuándo se midió; no es secreto. */
    fun restante(c: Context): Pair<Long, Long>? = prefs(c).takeIf { it.contains("restante_s") }?.let { it.getLong("restante_s", 0) to it.getLong("restante_en", 0) }

    fun guardarRestante(c: Context, segundos: Long, ahora: Long = System.currentTimeMillis()) =
        prefs(c).edit().putLong("restante_s", segundos).putLong("restante_en", ahora).apply()
}

/** Inicio y cierre de sesión directos (FUNCIÓN EN PRUEBAS). */
object NautaDirecto {
    fun redWifi(c: Context): Network? {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        return cm.allNetworks.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    suspend fun autenticar(c: Context, cuenta: CuentaNauta): ResultadoLogin = withContext(Dispatchers.IO) {
        if (SesionNauta.cuenta(c) != null) return@withContext ResultadoLogin.SinPortal("Ya hay una sesión abierta. Ciérrala antes de entrar con otra cuenta.")
        val red = redWifi(c) ?: return@withContext ResultadoLogin.SinPortal("Conéctate primero a una Wi-Fi de ETECSA (WIFI_ETECSA o tu Nauta Hogar).")
        val clave = try { RepositorioNauta.de(c).contrasena(cuenta.id) } catch (e: org.arviko.connect.datos.ContrasenaIlegible) {
            return@withContext ResultadoLogin.SinPortal("No pude leer la contraseña guardada de esta cuenta. La cuenta sigue aquí: mantenla pulsada, «Editar» y escribe la contraseña otra vez.")
        } ?: return@withContext ResultadoLogin.SinPortal("Esta cuenta no tiene contraseña guardada.")
        val r = try { PortalNauta.autenticar(TransporteWifi(red), cuenta.usuario, clave) } catch (e: Exception) {
            clave.fill('\u0000'); ResultadoLogin.SinPortal("ETECSA no responde. Comprueba la Wi-Fi y vuelve a intentarlo.")
        }
        if (r is ResultadoLogin.Conectado) {
            SesionNauta.guardar(c, cuenta, r.sesion)
            r.sesion?.let { d -> runCatching { PortalNauta.tiempoRestante(TransporteWifi(red), d) }.getOrNull()?.let { SesionNauta.guardarRestante(c, it) } }
            ContadorSesion.iniciar(c, titulo = "Conectado con ${cuenta.alias}")
        }
        r
    }

    /** Vuelve a preguntar al portal cuánto tiempo queda (si la sesión lo permite). */
    suspend fun refrescarRestante(c: Context): Long? = withContext(Dispatchers.IO) {
        val d = SesionNauta.leer(c) ?: return@withContext null
        val red = redWifi(c) ?: return@withContext null
        PortalNauta.tiempoRestante(TransporteWifi(red), d)?.also { SesionNauta.guardarRestante(c, it); ContadorSesion.renotificar(c) }
    }

    /** Cierra en ETECSA si se puede; en todo caso deja de contar. Devuelve si ETECSA confirmó. */
    suspend fun cerrar(c: Context): Boolean = withContext(Dispatchers.IO) {
        val datos = SesionNauta.leer(c)
        val red = redWifi(c)
        val ok = datos != null && datos.urlCierre.isNotBlank() && red != null && PortalNauta.cerrar(TransporteWifi(red), datos)
        AvisoNauta.cancelar(c)
        SesionNauta.borrar(c)
        ContadorSesion.terminar(c)
        ok
    }
}

/** Botón «Cerrar sesión» de la notificación. */
class CerrarSesionReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { NautaDirecto.cerrar(c.applicationContext) } finally { fin.finish() } }
    }
}
