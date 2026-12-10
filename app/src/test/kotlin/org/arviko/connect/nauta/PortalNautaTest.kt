package org.arviko.connect.nauta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HTML SINTÉTICO, escrito para la prueba: no es el del portal real de ETECSA (aún no lo tenemos).
 * Sirve para comprobar que el lector es tolerante y las reglas de seguridad.
 */
class PortalNautaTest {
    private val login = """
        <html><body><form id="formulario" action="/LoginServlet" method="post">
          <input type="hidden" name="CSRFHW" value="abc123">
          <input type="hidden" name="wlanuserip" value="10.0.0.5">
          <input type='text' name='username' placeholder='Usuario'>
          <input type="password" name="password">
          <input type="submit" value="Aceptar">
        </form></body></html>""".trimIndent()

    private val sesion = """
        <html><body><p>Usted está conectado</p>
          <form action="https://secure.etecsa.net:8443/LogoutServlet" method="post">
            <input type="hidden" name="ATTRIBUTE_UUID" value="UUID-PRUEBA"><input type="hidden" name="username" value="u@nauta.com.cu">
            <input type="submit" value="Cerrar sesión">
          </form></body></html>""".trimIndent()

    private class Simulado(val pagina: Pagina, val respuesta: Pagina?, val falloGet: Exception? = null) : Transporte {
        val posts = mutableListOf<Pair<String, List<Pair<String, String>>>>()
        override fun get(url: String): Pagina { falloGet?.let { throw it }; return pagina }
        override fun post(url: String, campos: List<Pair<String, Any>>): Pagina {
            posts += url to campos.map { (k, v) -> k to if (v is CharArray) String(v) else v.toString() }
            return respuesta!!
        }
    }

    @Test fun rellenaElFormularioSinNombresFijosYEntra() {
        val t = Simulado(Pagina("https://secure.etecsa.net:8443/", login), Pagina("https://secure.etecsa.net:8443/LoginServlet", sesion))
        val clave = "secreta".toCharArray()
        val r = PortalNauta.autenticar(t, "u@nauta.com.cu", clave)
        assertEquals("https://secure.etecsa.net:8443/LoginServlet", t.posts.single().first)
        assertEquals(listOf("CSRFHW" to "abc123", "wlanuserip" to "10.0.0.5", "username" to "u@nauta.com.cu", "password" to "secreta", "" to ""),
            t.posts.single().second.filter { it.first != "" }.plus("" to ""))
        assertTrue(clave.all { it == '\u0000' })  // la contraseña se borra de memoria
        val s = (r as ResultadoLogin.Conectado).sesion!!
        assertEquals("https://secure.etecsa.net:8443/LogoutServlet", s.urlCierre)
        assertEquals(listOf("ATTRIBUTE_UUID" to "UUID-PRUEBA", "username" to "u@nauta.com.cu"), s.campos)
    }

    @Test fun conCertificadoNoReconocidoNoSeEnviaNada() {
        val t = Simulado(Pagina("", ""), null, CertificadoNoValido())
        val clave = "secreta".toCharArray()
        assertEquals(ResultadoLogin.SinCertificado, PortalNauta.autenticar(t, "u@nauta.com.cu", clave))
        assertTrue(t.posts.isEmpty())
        assertTrue(clave.all { it == '\u0000' })
    }

    @Test fun nuncaEnviaFueraDelDominioOficial() {
        val falso = login.replace("/LoginServlet", "https://otro-sitio.com/robar")
        val t = Simulado(Pagina("https://secure.etecsa.net:8443/", falso), null)
        assertTrue(PortalNauta.autenticar(t, "u@nauta.com.cu", "x".toCharArray()) is ResultadoLogin.SinPortal)
        assertTrue(t.posts.isEmpty())
        val redirigido = Simulado(Pagina("https://portal-falso.com/", login), null)
        assertTrue(PortalNauta.autenticar(redirigido, "u@nauta.com.cu", "x".toCharArray()) is ResultadoLogin.SinPortal)
        assertTrue(PortalNauta.autenticar(redirigido, "u", "x".toCharArray(), "http://secure.etecsa.net/") is ResultadoLogin.SinPortal)
    }

    @Test fun contrasenaMalSeDiceTalCual() {
        val mal = login.replace("</body>", "<script>alert('Usuario o contraseña incorrectos');</script></body>")
        val t = Simulado(Pagina("https://secure.etecsa.net:8443/", login), Pagina("https://secure.etecsa.net:8443/LoginServlet", mal))
        assertEquals(ResultadoLogin.Rechazado("Usuario o contraseña incorrectos"), PortalNauta.autenticar(t, "u@nauta.com.cu", "x".toCharArray()))
    }

    @Test fun cierraLaSesionConLosDatosGuardados() {
        val t = Simulado(Pagina("", ""), Pagina("https://secure.etecsa.net:8443/LogoutServlet", "<p>Sesión cerrada</p>"))
        assertTrue(PortalNauta.cerrar(t, DatosSesion("https://secure.etecsa.net:8443/LogoutServlet", "post", listOf("ATTRIBUTE_UUID" to "U"))))
        assertEquals(listOf("ATTRIBUTE_UUID" to "U"), t.posts.single().second)
    }

    /** Tiempo restante: solo «hh:mm:ss» exacto cuenta; cualquier otra respuesta no se enseña. */
    @Test fun tiempoRestanteSoloSiElPortalLoDiceClaro() {
        assertEquals(3723L, PortalNauta.leerTiempo("01:02:03"))
        assertEquals(360000L, PortalNauta.leerTiempo(" 100:00:00 "))
        assertEquals(440L * 3600 + 15 * 60 + 21, PortalNauta.leerTiempo("440:15:21"))
        assertEquals(9999L * 3600 + 59 * 60 + 59, PortalNauta.leerTiempo("9999:59:59"))
        assertEquals(null, PortalNauta.leerTiempo("10000:00:00"))
        assertEquals(null, PortalNauta.leerTiempo("errorop"))
        assertEquals(null, PortalNauta.leerTiempo("Usted está conectado 01:02:03 hace rato"))
        val d = DatosSesion("https://secure.etecsa.net:8443/LogoutServlet", "post", listOf("ATTRIBUTE_UUID" to "UUID-PRUEBA", "username" to "u@nauta.com.cu"))
        val t = Simulado(Pagina("", ""), Pagina(PortalNauta.CONSULTA, "02:30:00"))
        assertEquals(9000L, PortalNauta.tiempoRestante(t, d))
        assertEquals(PortalNauta.CONSULTA, t.posts.single().first)
        assertEquals(listOf("op" to "getLeftTime", "ATTRIBUTE_UUID" to "UUID-PRUEBA", "username" to "u@nauta.com.cu"), t.posts.single().second)
        assertTrue(t.posts.single().second.none { it.first.contains("pass", true) })
        // Sin identificador de sesión no se pregunta; con respuesta rara, null.
        assertEquals(null, PortalNauta.tiempoRestante(Simulado(Pagina("", ""), null), d.copy(campos = emptyList())))
        assertEquals(null, PortalNauta.tiempoRestante(Simulado(Pagina("", ""), Pagina("", "<html>error</html>")), d))
    }

    @Test fun recogeLosDatosDeSesionDelCodigoDeLaPagina() {
        val html = "<script>var urlParam = 'ATTRIBUTE_UUID=ABC123&CSRFHW=x9&wlanuserip=10.0.0.5';</script>"
        val d = PortalNauta.conDatosDePagina(DatosSesion("https://secure.etecsa.net:8443/LogoutServlet", "get", emptyList()), html)!!
        assertEquals(listOf("ATTRIBUTE_UUID" to "ABC123", "CSRFHW" to "x9", "wlanuserip" to "10.0.0.5"), d.campos)
    }
}
