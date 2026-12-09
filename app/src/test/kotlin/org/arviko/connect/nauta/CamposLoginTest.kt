package org.arviko.connect.nauta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Árboles de pantalla INVENTADOS para la prueba (no son el HTML real del portal). */
class CamposLoginTest {
    private fun portal(dominio: String, extra: List<Nodo<String>> = emptyList()) = Nodo<String>(null, hijos = listOf(
        Nodo(null, dominio = dominio, hijos = listOf(
            Nodo("u", tipoHtml = "text", nombreHtml = "username"),
            Nodo("p", tipoHtml = "password", nombreHtml = "password", esContrasena = true),
        ) + extra),
    ))

    @Test fun rellenaElPortalOficialEnElNavegador() =
        assertEquals(Campos("u", "p"), CamposLogin.buscar(portal("secure.etecsa.net"), "com.android.chrome"))

    @Test fun tambienEnElInicioDeSesionWifi() =
        assertEquals(Campos("u", "p"), CamposLogin.buscar(portal("secure.etecsa.net:8443"), "com.android.captiveportallogin"))

    @Test fun nadaEnOtroDominio() {
        assertNull(CamposLogin.buscar(portal("secure.etecsa.net.falso.com"), "com.android.chrome"))
        assertNull(CamposLogin.buscar(portal("etecsa.net"), "com.android.chrome"))
        assertNull(CamposLogin.buscar(portal("ejemplo.com"), "com.android.chrome"))
    }

    @Test fun nadaSiSeMezclaOtroDominio() =
        assertNull(CamposLogin.buscar(portal("secure.etecsa.net", listOf(Nodo("x", dominio = "otro.com", tipoHtml = "text"))), "com.android.chrome"))

    @Test fun nadaEnAppsQueNoSonNavegadores() =
        assertNull(CamposLogin.buscar(portal("secure.etecsa.net"), "com.app.cualquiera"))

    @Test fun nadaSinCampoDeContrasena() {
        val sinClave = Nodo<String>(null, dominio = "secure.etecsa.net", hijos = listOf(Nodo("u", tipoHtml = "text")))
        assertNull(CamposLogin.buscar(sinClave, "com.android.chrome"))
    }

    @Test fun usuarioSinNombreConocidoEsElCampoAnterior() {
        val raro = Nodo<String>(null, dominio = "secure.etecsa.net", hijos = listOf(
            Nodo("buscar", tipoHtml = "search"), Nodo("u2", tipoHtml = "text", nombreHtml = "campo1"),
            Nodo("p2", tipoHtml = "password", esContrasena = true)))
        assertEquals(Campos("u2", "p2"), CamposLogin.buscar(raro, "org.mozilla.firefox"))
    }
}
