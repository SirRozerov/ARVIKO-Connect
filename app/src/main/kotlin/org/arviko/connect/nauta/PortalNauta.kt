package org.arviko.connect.nauta

import java.net.URI

/*
 * Inicio de sesión en el portal cautivo de Nauta (FUNCIÓN EN PRUEBAS: aún no hay HTML real del portal).
 * El lector de formularios es tolerante: no supone nombres fijos de campos. Reglas de seguridad:
 * - Solo HTTPS y solo el dominio oficial (secure.etecsa.net), también para el destino del formulario.
 * - Verificación TLS del sistema, sin excepciones: si el certificado no valida, se para ANTES de
 *   mandar la contraseña.
 * - La contraseña va en un CharArray que se borra al terminar y nunca se escribe en registros.
 */

/** El certificado del portal no lo reconoce Android: no se envía nada. */
class CertificadoNoValido(causa: Throwable? = null) : Exception("Certificado no reconocido", causa)

/** Lo que devuelve el portal: la URL final (tras redirecciones) y el HTML. */
data class Pagina(val url: String, val html: String)

/** Cómo se habla con el portal (en el teléfono: la red Wi-Fi; en las pruebas: uno simulado). */
interface Transporte {
    fun get(url: String): Pagina

    /** [campos] en orden; los valores CharArray (la contraseña) los borra quien llama. */
    fun post(url: String, campos: List<Pair<String, Any>>): Pagina
}

data class Campo(val nombre: String, val tipo: String, val valor: String)

data class Formulario(val accion: String, val metodo: String, val campos: List<Campo>) {
    val contrasena: Campo? get() = campos.firstOrNull { it.tipo == "password" }
    val usuario: Campo? get() {
        val clave = contrasena
        val conocidos = setOf("username", "usuario", "user", "login", "email")
        return campos.firstOrNull { it.nombre.lowercase() in conocidos && it !== clave }
            ?: campos.takeWhile { it !== clave }.lastOrNull { it.tipo in setOf("text", "email") }
    }
}

object LectorHtml {
    private val FORM = Regex("""<form\b([^>]*)>(.*?)</form>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val INPUT = Regex("""<input\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val ATRIB = Regex("""([a-zA-Z_:-]+)\s*=\s*("([^"]*)"|'([^']*)'|([^\s>]+))""")

    fun atributos(texto: String): Map<String, String> = ATRIB.findAll(texto).associate { m ->
        m.groupValues[1].lowercase() to (m.groups[3]?.value ?: m.groups[4]?.value ?: m.groups[5]?.value ?: "").let(::desescapar)
    }

    private fun desescapar(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")

    fun formularios(html: String, base: String): List<Formulario> = FORM.findAll(html).map { f ->
        val a = atributos(f.groupValues[1])
        val campos = INPUT.findAll(f.groupValues[2]).mapNotNull { i ->
            val at = atributos(i.groupValues[1])
            val nombre = at["name"] ?: return@mapNotNull null
            Campo(nombre, (at["type"] ?: "text").lowercase(), at["value"] ?: "")
        }.toList()
        Formulario(resolver(base, a["action"] ?: ""), (a["method"] ?: "get").lowercase(), campos)
    }.toList()

    fun resolver(base: String, ruta: String): String = runCatching { URI(base).resolve(ruta.trim()).toString() }.getOrDefault(ruta)

    /** El formulario de entrada: el que pide contraseña. */
    fun login(html: String, base: String) = formularios(html, base).firstOrNull { it.contrasena != null }

    /** Texto visible aproximado (para enseñar el mensaje del portal tal cual). */
    fun texto(html: String): String = html
        .replace(Regex("""<(script|style)\b.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
        .replace(Regex("<[^>]+>"), " ").let(::desescapar).replace(Regex("\\s+"), " ").trim()

    /** Mensajes en alert('...') que usan muchos portales para los errores. */
    fun alertas(html: String): List<String> = Regex("""alert\(\s*["']([^"']+)["']""").findAll(html).map { it.groupValues[1] }.toList()
}

/** Datos que deja el portal para cerrar la sesión luego (se guardan cifrados). */
data class DatosSesion(val urlCierre: String, val metodo: String, val campos: List<Pair<String, String>>)

sealed interface ResultadoLogin {
    data class Conectado(val sesion: DatosSesion?) : ResultadoLogin
    data class Rechazado(val mensaje: String) : ResultadoLogin
    data object SinCertificado : ResultadoLogin
    data class SinPortal(val motivo: String) : ResultadoLogin
}

object PortalNauta {
    const val PORTAL = "https://secure.etecsa.net:8443/"
    private val CIERRE = Regex("""logout|cerrar|desconect""", RegexOption.IGNORE_CASE)
    private val AVISOS_MAL = Regex("""incorrect|no v[aá]lid|inv[aá]lid|no existe|bloquead|saldo insuficiente|no tiene saldo|captcha|ya est[aá] conectad|error""",
        RegexOption.IGNORE_CASE)

    fun oficial(url: String): Boolean = runCatching {
        val u = URI(url)
        u.scheme.equals("https", true) && ReglasAutocompletado.dominioPermitido(u.host)
    }.getOrDefault(false)

    /** Un intento por toque: GET del portal, rellenar su formulario y POST. Borra [clave] al terminar. */
    fun autenticar(t: Transporte, usuario: String, clave: CharArray, inicio: String = PORTAL): ResultadoLogin {
        try {
            if (!oficial(inicio)) return ResultadoLogin.SinPortal("Dirección no oficial")
            val pagina = try { t.get(inicio) } catch (e: CertificadoNoValido) { return ResultadoLogin.SinCertificado }
            if (!oficial(pagina.url)) return ResultadoLogin.SinPortal("El portal redirigió fuera de ETECSA")
            val form = LectorHtml.login(pagina.html, pagina.url)
                ?: return ResultadoLogin.SinPortal("No encontré el formulario de entrada. ¿Estás conectado a una Wi-Fi de ETECSA?")
            if (!oficial(form.accion)) return ResultadoLogin.SinPortal("El formulario envía fuera de ETECSA")
            val u = form.usuario ?: return ResultadoLogin.SinPortal("El formulario no tiene campo de usuario")
            val k = form.contrasena!!
            val campos: List<Pair<String, Any>> = form.campos.filter { it.tipo != "submit" || it === form.campos.lastOrNull { c -> c.tipo == "submit" } }
                .map { c -> c.nombre to (when { c === u -> usuario; c === k -> clave; else -> c.valor } as Any) }
            val resp = try { t.post(form.accion, campos) } catch (e: CertificadoNoValido) { return ResultadoLogin.SinCertificado }
            return clasificar(resp)
        } finally {
            clave.fill('\u0000')
        }
    }

    /** ¿Entró? Si la respuesta vuelve a pedir contraseña o trae un aviso de error, no. */
    fun clasificar(p: Pagina): ResultadoLogin {
        val aviso = LectorHtml.alertas(p.html).firstOrNull()
        if (LectorHtml.login(p.html, p.url) != null || (aviso != null && AVISOS_MAL.containsMatchIn(aviso))) {
            return ResultadoLogin.Rechazado(aviso ?: LectorHtml.texto(p.html).take(200).ifBlank { "El portal no aceptó la entrada." })
        }
        val texto = LectorHtml.texto(p.html)
        if (AVISOS_MAL.containsMatchIn(texto) && !CIERRE.containsMatchIn(p.html)) return ResultadoLogin.Rechazado(texto.take(200))
        return ResultadoLogin.Conectado(conDatosDePagina(datosCierre(p), p.html))
    }

    /** Busca cómo cerrar la sesión: un formulario o un enlace de salida (con sus datos ocultos). */
    fun datosCierre(p: Pagina): DatosSesion? {
        LectorHtml.formularios(p.html, p.url).firstOrNull { f -> CIERRE.containsMatchIn(f.accion) || f.campos.any { CIERRE.containsMatchIn(it.nombre + it.valor) } }
            ?.takeIf { oficial(it.accion) }
            ?.let { f -> return DatosSesion(f.accion, f.metodo, f.campos.filter { it.tipo == "hidden" }.map { it.nombre to it.valor }) }
        Regex("""(?:href|action)\s*=\s*["']([^"']*(?:logout|cerrar|desconect)[^"']*)["']""", RegexOption.IGNORE_CASE).find(p.html)?.let { m ->
            val url = LectorHtml.resolver(p.url, m.groupValues[1].replace("&amp;", "&"))
            if (oficial(url)) return DatosSesion(url, "get", emptyList())
        }
        return null
    }

    /** Consulta de tiempo del portal oficial (mismo dominio y TLS estricto que la entrada). */
    const val CONSULTA = "https://secure.etecsa.net:8443/EtecsaQueryServlet"
    private val HHMMSS = Regex("""^\s*(\d{1,4}):([0-5]\d):([0-5]\d)\s*$""")

    /** Campos de la sesión que el portal usa para identificarla (si los deja en la página). */
    private val CLAVES_SESION = listOf("ATTRIBUTE_UUID", "CSRFHW", "wlanuserip", "loggerId", "username")

    /** «hh:mm:ss» exacto → segundos; cualquier otra cosa → null (no se inventa nada). */
    fun leerTiempo(texto: String): Long? = HHMMSS.find(texto)?.destructured?.let { (h, m, s) -> h.toLong() * 3600 + m.toLong() * 60 + s.toLong() }

    /**
     * Tiempo que le queda a la cuenta según el portal, o null si no lo dice claro.
     * Solo se pregunta si la sesión trae su identificador (ATTRIBUTE_UUID); nunca se manda la contraseña.
     * Verificado en campo el 10 dic 2026: el portal real devolvió el tiempo de una cuenta con más de 400 h.
     */
    fun tiempoRestante(t: Transporte, s: DatosSesion): Long? = runCatching {
        if (s.campos.none { it.first.equals("ATTRIBUTE_UUID", true) && it.second.isNotBlank() }) return null
        val campos: List<Pair<String, Any>> = listOf("op" to "getLeftTime") +
            s.campos.filter { (n, _) -> CLAVES_SESION.any { it.equals(n, true) } }
        leerTiempo(LectorHtml.texto(t.post(CONSULTA, campos).html))
    }.getOrNull()

    /** Si la página de «conectado» deja los datos de la sesión en su código (NOMBRE=valor), se añaden. */
    fun conDatosDePagina(d: DatosSesion?, html: String): DatosSesion? {
        val extra = CLAVES_SESION.mapNotNull { n ->
            Regex("""\b${n}\s*[=:]\s*["']?([A-Za-z0-9._@-]{1,128})""").find(html)?.let { n to it.groupValues[1] }
        }.filter { (n, _) -> d?.campos?.none { it.first.equals(n, true) } ?: true }
        if (extra.isEmpty()) return d
        return d?.copy(campos = d.campos + extra) ?: if (extra.any { it.first == "ATTRIBUTE_UUID" }) DatosSesion("", "post", extra) else null
    }

    fun cerrar(t: Transporte, s: DatosSesion): Boolean = runCatching {
        if (!oficial(s.urlCierre)) return false
        if (s.metodo == "post") t.post(s.urlCierre, s.campos) else t.get(s.urlCierre)
        true
    }.getOrDefault(false)
}
