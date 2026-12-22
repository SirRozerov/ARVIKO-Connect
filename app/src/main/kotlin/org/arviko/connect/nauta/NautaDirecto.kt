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
class TransporteWifi(private val red: Network, private val esperaConexion: Int = 15_000, private val esperaLectura: Int = 20_000) : Transporte {
    private val galletas = linkedMapOf<String, String>()

    private fun abrir(url: String): HttpsURLConnection {
        require(PortalNauta.oficial(url)) { "Dirección no oficial" }
        val con = red.openConnection(URL(url)) as? HttpsURLConnection ?: error("Solo HTTPS")
        // Sin TrustManager ni HostnameVerifier propios: los del sistema, estrictos.
        con.connectTimeout = esperaConexion; con.readTimeout = esperaLectura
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
        val cuerpo = TransporteCodigo.codificar(campos)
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
    // Variable solo para las pruebas: Robolectric no tiene el almacén de claves de Android.
    internal var cifrador = CifradorAesGcm(ClaveKeystore::obtener)

    fun cuenta(c: Context): String? = prefs(c).getString("cuenta", null)
    fun alias(c: Context): String? = prefs(c).getString("alias", null)

    fun guardar(c: Context, cuenta: CuentaNauta, datos: DatosSesion?) {
        val e = prefs(c).edit().putString("cuenta", cuenta.id).putString("alias", cuenta.alias)
        if (datos != null) {
            val texto = PortalNauta.serializar(datos)
            val s = cifrador.cifrar(texto, AAD); texto.fill('\u0000')
            e.putString("iv", Base64.encodeToString(s.iv, Base64.NO_WRAP)).putString("datos", Base64.encodeToString(s.datos, Base64.NO_WRAP))
        }
        e.apply()
    }

    fun leer(c: Context): DatosSesion? = runCatching {
        val p = prefs(c)
        val s = Sellado(Base64.decode(p.getString("iv", null) ?: return null, Base64.NO_WRAP), Base64.decode(p.getString("datos", null) ?: return null, Base64.NO_WRAP))
        PortalNauta.deserializar(String(cifrador.descifrar(s, AAD)))
    }.getOrNull()

    fun borrar(c: Context) = prefs(c).edit().clear().apply()

    /** Tiempo restante que dio el portal (segundos) y cuándo se midió; no es secreto. */
    fun restante(c: Context): Pair<Long, Long>? = prefs(c).takeIf { it.contains("restante_s") }?.let { it.getLong("restante_s", 0) to it.getLong("restante_en", 0) }

    fun guardarRestante(c: Context, segundos: Long, ahora: Long = System.currentTimeMillis()) =
        prefs(c).edit().putLong("restante_s", segundos).putLong("restante_en", ahora).apply()
}

/** Inicio y cierre de sesión directos (FUNCIÓN EN PRUEBAS). */
object NautaDirecto {
    /**
     * La Wi-Fi de verdad. Una VPN activa también dice «Wi-Fi» (hereda el transporte de la red que usa):
     * si se eligiera, el login y el cierre saldrían por la VPN y el portal no los vería.
     */
    fun redWifi(c: Context): Network? {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        return elegirWifi(cm.allNetworks.mapNotNull { n ->
            cm.getNetworkCapabilities(n)?.let { k ->
                n to RasgosRed(k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI), k.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
            }
        })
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
            ReconexionNauta.alEntrar(c)
            AvisoPocoTiempo.nuevaSesion(c)
            r.sesion?.let { d -> runCatching { PortalNauta.tiempoRestante(TransporteWifi(red), d) }.getOrNull()?.let { SesionNauta.guardarRestante(c, it) } }
            AvisoPocoTiempo.reprogramar(c)
            ContadorSesion.iniciar(c, titulo = "Conectado con ${cuenta.alias}", alias = cuenta.alias.ifBlank { "Cuenta Nauta" })
            withContext(Dispatchers.Main) { org.arviko.connect.datos.Logros.conseguir(c, org.arviko.connect.datos.Logro.PRIMERA_NAUTA) }
        }
        r
    }

    /** Vuelve a preguntar al portal cuánto tiempo queda (si la sesión lo permite). */
    suspend fun refrescarRestante(c: Context): Long? = withContext(Dispatchers.IO) {
        val d = SesionNauta.leer(c) ?: return@withContext null
        val red = redWifi(c) ?: return@withContext null
        PortalNauta.tiempoRestante(TransporteWifi(red), d)?.also { SesionNauta.guardarRestante(c, it); ContadorSesion.renotificar(c); AvisoPocoTiempo.reprogramar(c) }
    }

    /**
     * Cierre nativo en ETECSA. Los datos de la sesión solo se borran si ETECSA la da por cerrada (o no hay con qué
     * cerrarla): si falla la red, se conservan para volver a intentarlo, aunque Android haya matado la app.
     */
    suspend fun cerrar(c: Context, desdeReceptor: Boolean = false): ResultadoCierre = withContext(Dispatchers.IO) {
        val datos = SesionNauta.leer(c)
        val r = when {
            !PortalNauta.puedeCerrar(datos) -> ResultadoCierre.SIN_DATOS
            // Un receptor (botón de la notificación, alarma) debe acabar en unos 10 s o Android lo da por colgado.
            desdeReceptor -> redWifi(c)?.let { PortalNauta.cerrar(TransporteWifi(it, 3_000, 4_000), datos, plazoMs = 9_000, intentoMaxMs = 7_000) } ?: ResultadoCierre.SIN_WIFI
            else -> redWifi(c)?.let { PortalNauta.cerrar(TransporteWifi(it, 6_000, 8_000), datos) } ?: ResultadoCierre.SIN_WIFI
        }
        if (r == ResultadoCierre.CERRADA || r == ResultadoCierre.YA_CERRADA || r == ResultadoCierre.SIN_DATOS) olvidar(c)
        r
    }

    /** Deja de recordar la sesión sin avisar a ETECSA (si allí siguiera abierta, caduca sola). */
    fun olvidar(c: Context) {
        AvisoNauta.cancelar(c)
        AvisoPocoTiempo.cancelar(c)
        SesionNauta.borrar(c)
        ContadorSesion.terminar(c)
    }

    fun titulo(r: ResultadoCierre): String = when (r) {
        ResultadoCierre.CERRADA -> "Sesión Nauta cerrada"
        ResultadoCierre.YA_CERRADA -> "La sesión Nauta ya estaba cerrada"
        else -> "No se cerró la sesión Nauta"
    }

    fun mensaje(r: ResultadoCierre): String = when (r) {
        ResultadoCierre.CERRADA -> "Sesión cerrada en ETECSA."
        ResultadoCierre.YA_CERRADA -> "ETECSA dice que esa sesión ya no estaba abierta."
        ResultadoCierre.SIN_RED -> "No se pudo cerrar la sesión. Vuelve a intentarlo."
        ResultadoCierre.SIN_WIFI -> "Para cerrar la sesión, conéctate otra vez a la Wi-Fi de ETECSA y vuelve a intentarlo."
        ResultadoCierre.SIN_DATOS -> "Esta sesión no guardó sus datos de cierre. Ciérrala en el portal."
    }

    const val AVISO_PORTAL = "En el portal, si dice «ya estás conectado», apaga el Wi-Fi y espera 1–2 min."
}

data class RasgosRed(val wifi: Boolean, val vpn: Boolean)

fun <T> elegirWifi(redes: List<Pair<T, RasgosRed>>): T? = redes.firstOrNull { (_, r) -> r.wifi && !r.vpn }?.first

/** Botón «Cerrar sesión» de la notificación. */
class CerrarSesionReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val r = runCatching { NautaDirecto.cerrar(c.applicationContext, desdeReceptor = true) }.getOrDefault(ResultadoCierre.SIN_RED)
                if (r != ResultadoCierre.CERRADA) AvisoNauta.notificar(c.applicationContext, NautaDirecto.titulo(r), NautaDirecto.mensaje(r))
            } finally { fin.finish() }
        }
    }
}
