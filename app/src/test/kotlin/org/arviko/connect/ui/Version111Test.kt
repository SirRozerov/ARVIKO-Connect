package org.arviko.connect.ui

import org.arviko.connect.nauta.ReconexionNauta
import org.arviko.connect.red.GastoApp
import org.arviko.connect.red.GastoDatos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Version111Test {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun reconexionApagadaPorDefecto() {
        assertFalse(ReconexionNauta.activa(app))
    }

    @Test fun reconectaSoloEnLaMismaWifiConSesionYPortal() {
        assertTrue(ReconexionNauta.debeReconectar(true, "c1", "WIFI_ETECSA", "\"WIFI_ETECSA\"", pidePortal = true, enCurso = false))
        assertFalse(ReconexionNauta.debeReconectar(false, "c1", "WIFI_ETECSA", "WIFI_ETECSA", true, false))
        assertFalse(ReconexionNauta.debeReconectar(true, null, "WIFI_ETECSA", "WIFI_ETECSA", true, false))
        assertFalse(ReconexionNauta.debeReconectar(true, "c1", "WIFI_ETECSA", "OtraWifi", true, false))
        assertFalse(ReconexionNauta.debeReconectar(true, "c1", "", "WIFI_ETECSA", true, false))
        assertFalse(ReconexionNauta.debeReconectar(true, "c1", "<unknown ssid>", "<unknown ssid>", true, false))
        assertFalse(ReconexionNauta.debeReconectar(true, "c1", "WIFI_ETECSA", "WIFI_ETECSA", pidePortal = false, enCurso = false))
        assertFalse(ReconexionNauta.debeReconectar(true, "c1", "WIFI_ETECSA", "WIFI_ETECSA", true, enCurso = true))
        assertEquals(3, ReconexionNauta.MAX_INTENTOS)
    }

    @Test fun gastoPorAppAgrupaElRestoEnOtras() {
        val l = GastoDatos.agrupar(mapOf("A" to 50L, "B" to 300L, "C" to 0L, GastoDatos.OTRAS to 20L, "D" to 10L), max = 2)
        assertEquals(listOf(GastoApp("B", 300), GastoApp("A", 50), GastoApp(GastoDatos.OTRAS, 30)), l)
        assertEquals(emptyList<GastoApp>(), GastoDatos.agrupar(emptyMap(), 6))
    }

    @Test fun sinPermisoDeVerTodasLasApps() {
        val pedidos = Regex("""<uses-permission android:name="android\.permission\.(\w+)"([^/]*)/>""").findAll(
            java.io.File("src/main/AndroidManifest.xml").readText())
            .filterNot { "tools:node=\"remove\"" in it.groupValues[2] }.map { it.groupValues[1] }.toSet()
        assertTrue("CALL_PHONE" in pedidos)
        listOf("QUERY_ALL_PACKAGES", "ACCESS_BACKGROUND_LOCATION", "READ_SMS", "RECEIVE_SMS", "SEND_SMS").forEach { assertFalse(it, it in pedidos) }
    }
}
