package org.arviko.connect.ui

import org.arviko.connect.datos.TipoCuenta
import org.junit.Assert.assertEquals
import org.junit.Test

class RedWifiTest {
    @Test fun estados() {
        assertEquals(EstadoWifi.SinWifi, estadoWifi(false, true, true, true, "casa"))
        assertEquals(EstadoWifi.SinPermiso, estadoWifi(true, false, false, true, null))
        assertEquals(EstadoWifi.SoloAproximada, estadoWifi(true, false, true, true, "<unknown ssid>"))
        assertEquals(EstadoWifi.UbicacionApagada, estadoWifi(true, true, true, false, null))
        assertEquals(EstadoWifi.Conocida("casa"), estadoWifi(true, true, true, true, "\"casa\""))
        // Todo concedido y aun así sin nombre (VPN, fabricante): sin aviso fijo.
        assertEquals(EstadoWifi.Desconocida, estadoWifi(true, true, true, true, "<unknown ssid>"))
        assertEquals("Wi-Fi conectada", textoWifi(EstadoWifi.Desconocida))
    }

    @Test fun tipos() {
        assertEquals(TipoCuenta.HOGAR, tipoDeWifi(EstadoWifi.Conocida("nauta_hogar_1234")))
        assertEquals(TipoCuenta.WIFI, tipoDeWifi(EstadoWifi.Conocida("WIFI_ETECSA")))
        assertEquals(null, tipoDeWifi(EstadoWifi.Conocida("casa")))
    }
}
