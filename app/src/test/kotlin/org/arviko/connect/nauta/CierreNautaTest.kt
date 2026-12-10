package org.arviko.connect.nauta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class CierreNautaTest {
    private val datos = DatosSesion(PortalNauta.CIERRE, "get", listOf(
        "ATTRIBUTE_UUID" to "A1B2C3", "username" to "u@nauta.com.cu", "CSRFHW" to "csrf9", "wlanuserip" to "10.190.1.2", "loggerId" to "2026+u"))

    private class Guion(vararg val respuestas: Any) : Transporte {
        val pedidas = mutableListOf<String>()
        val posts = mutableListOf<List<Pair<String, String>>>()
        private var i = 0
        private fun siguiente(): Pagina = when (val r = respuestas[minOf(i++, respuestas.lastIndex)]) {
            is Exception -> throw r
            is String -> Pagina(PortalNauta.CIERRE, r)
            else -> r as Pagina
        }
        override fun get(url: String): Pagina { pedidas += "GET $url"; return siguiente() }
        override fun post(url: String, campos: List<Pair<String, Any>>): Pagina {
            pedidas += "POST $url"; posts += campos.map { it.first to it.second.toString() }; return siguiente()
        }
    }

    private val sinEspera: (Long) -> Unit = {}

    @Test fun laPeticionDeCierreVaAlServletOficialConLosDatosDeLaSesion() {
        val t = Guion("<script>logoutcallback('SUCCESS');</script>")
        assertEquals(ResultadoCierre.CERRADA, PortalNauta.cerrar(t, datos, sinEspera))
        assertEquals("GET https://secure.etecsa.net:8443/LogoutServlet?CSRFHW=csrf9&username=u%40nauta.com.cu&ATTRIBUTE_UUID=A1B2C3&wlanuserip=10.190.1.2",
            t.pedidas.single())
    }

    @Test fun siFallaLaRedReintentaDosVecesYLuegoAvisa() {
        val esperas = mutableListOf<Long>()
        val t = Guion(IOException("sin red"), IOException("sin red"), IOException("sin red"))
        assertEquals(ResultadoCierre.SIN_RED, PortalNauta.cerrar(t, datos, esperar = { esperas += it }))
        assertEquals(3, t.pedidas.size)
        assertEquals(2, esperas.size)
    }

    @Test fun conPlazoCortoNoSeAlargaMasAllaDelLimite() {
        var ahora = 0L
        val t = object : Transporte {
            var pedidas = 0
            override fun get(url: String): Pagina { pedidas++; ahora += 7_000; throw IOException("lento") }
            override fun post(url: String, campos: List<Pair<String, Any>>): Pagina { pedidas++; ahora += 7_000; throw IOException("lento") }
        }
        assertEquals(ResultadoCierre.SIN_RED, PortalNauta.cerrar(t, datos, { e: Long -> ahora += e }, plazoMs = 9_000, intentoMaxMs = 7_000, reloj = { ahora }))
        assertEquals(1, t.pedidas)
    }

    @Test fun elSegundoIntentoVaPorPostConLoggerId() {
        val t = Guion(IOException("corte"), "logoutcallback('SUCCESS')")
        assertEquals(ResultadoCierre.CERRADA, PortalNauta.cerrar(t, datos, sinEspera))
        assertEquals("POST ${PortalNauta.CIERRE}", t.pedidas[1])
        assertEquals("loggerId" to "2026+u", t.posts.single().last())
    }

    @Test fun failureEsSesionYaCerradaYRespuestaRaraNoEsExito() {
        assertEquals(ResultadoCierre.YA_CERRADA, PortalNauta.cerrar(Guion("logoutcallback('FAILURE')"), datos, sinEspera))
        assertEquals(ResultadoCierre.SIN_RED, PortalNauta.cerrar(Guion("<html>Bienvenido</html>"), datos, sinEspera))
    }

    @Test fun unaRespuestaDesdeOtroSitioNoCuentaComoCierre() {
        val t = Guion(Pagina("https://otro.example/LogoutServlet", "SUCCESS"))
        assertEquals(ResultadoCierre.SIN_RED, PortalNauta.cerrar(t, datos, sinEspera))
    }

    @Test fun sinIdentificadorDeSesionNoSeIntenta() {
        val t = Guion("SUCCESS")
        assertEquals(ResultadoCierre.SIN_DATOS, PortalNauta.cerrar(t, datos.copy(campos = datos.campos.filter { it.first != "ATTRIBUTE_UUID" }), sinEspera))
        assertEquals(ResultadoCierre.SIN_DATOS, PortalNauta.cerrar(t, null, sinEspera))
        assertTrue(t.pedidas.isEmpty())
    }

    @Test fun losDatosSobrevivenAlTextoGuardado() {
        val raro = datos.copy(campos = datos.campos + ("extra" to "a\\nb\nc\\"))
        assertEquals(raro, PortalNauta.deserializar(String(PortalNauta.serializar(raro))))
    }

    @Test fun elIdentificadorNoSaleAlImprimirLosDatos() {
        assertFalse("A1B2C3" in datos.toString())
        assertFalse("10.190.1.2" in datos.toString())
    }

    @Test fun eligeLaWifiDeVerdadAunqueHayaUnaVpn() {
        val vpnSobreWifi = RasgosRed(wifi = true, vpn = true)
        val wifi = RasgosRed(wifi = true, vpn = false)
        val datosMoviles = RasgosRed(wifi = false, vpn = false)
        assertEquals("wlan0", elegirWifi(listOf("tun0" to vpnSobreWifi, "rmnet" to datosMoviles, "wlan0" to wifi)))
        assertNull(elegirWifi(listOf("tun0" to vpnSobreWifi, "rmnet" to datosMoviles)))
    }

    @Test fun elCodigoDeNautaNoEscribeEnRegistros() {
        val carpeta = listOf("src/main/kotlin/org/arviko/connect/nauta", "app/src/main/kotlin/org/arviko/connect/nauta").map(::File).first { it.isDirectory }
        carpeta.listFiles()!!.filter { it.extension == "kt" }.forEach { f ->
            val texto = f.readText()
            listOf("Log.", "println(", "printStackTrace", "RegistroTecnico").forEach { assertFalse("${f.name} usa $it", it in texto) }
        }
    }
}
