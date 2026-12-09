package org.arviko.connect.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Una compra o transferencia no se puede repetir en 30 s, ni con doble toque ni tras girar el teléfono
 * o que Android cierre la app (el bloqueo vive en disco). Números y PIN ficticios.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DobleEnvioTest {
    private val app get() = RuntimeEnvironment.getApplication()
    @org.junit.Before fun limpio() { org.arviko.connect.telefonia.RegistroTecnico.olvidarUssd(); org.arviko.connect.telefonia.compraAbiertaHasta = 0L }

    private fun nueva() = Telefonia(app, org.arviko.connect.datos.RepositorioConsultas.de(app), CoroutineScope(Dispatchers.Unconfined))

    @Test fun compraNoSeRepiteNiTrasRecrear() {
        val t0 = 1_000_000_000_000L
        assertNull(nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0))
        // Doble toque en la misma pantalla.
        assertNotNull(nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0 + 500))
        // Pantalla recreada (rotación o proceso nuevo): sigue bloqueado.
        assertEquals("Espera 30 segundos entre una compra y otra.", nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0 + 20_000))
    }

    @Test fun transferenciaNoSeRepiteNiTrasRecrear() {
        val t0 = 1_000_000_000_000L
        assertNull(nueva().transferir("51234567", 25, "4821".toCharArray(), t0))
        assertEquals("Espera 30 segundos entre una transferencia y otra.", nueva().transferir("51234567", 25, "4821".toCharArray(), t0 + 10_000))
    }

    @Test fun adelantoNoSeRepiteYElSaldoSePreguntaSoloAlVolver() {
        val t0 = System.currentTimeMillis()
        val t = nueva()
        assertNull(t.adelantarSaldo(25, t0))
        assertEquals("Espera 30 segundos antes de pedir otro adelanto.", nueva().adelantarSaldo(50, t0 + 5_000))
        assertEquals("Elige 25 o 50 CUP.", nueva().adelantarSaldo(30, t0 + 60_000))
        // Al volver enseguida no se pregunta nada (la ventana de ETECSA puede seguir abierta).
        assertEquals(false, t.alVolver("*222#", permiso = true, ahora = t0 + 5_000))
        // Sin permiso, tampoco.
        assertEquals(false, t.alVolver("*222#", permiso = false, ahora = t0 + 120_000))
    }

    @Test fun adelantarLaHoraDelTelefonoNoSaltaElBloqueo() {
        val t0 = 1_000_000_000_000L
        assertNull(nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0))
        // La hora del teléfono salta 2 horas, pero en tiempo real no han pasado 30 s.
        assertEquals("Espera 30 segundos entre una compra y otra.", nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0 + 7_200_000))
        // Pasado el minuto de la ventana de ETECSA (tiempo real) sí deja.
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(61))
        org.arviko.connect.telefonia.compraAbiertaHasta = 0L
        assertNull(nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0 + 7_200_000))
    }

    @Test fun ningunaOperacionMientrasLaVentanaDeEtecsaSigueAbierta() {
        val t0 = 1_000_000_000_000L
        assertNull(nueva().comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#", t0))
        // Android cierra ARVIKO (lo de memoria se pierde) y se intenta otra operación de otro tipo.
        org.arviko.connect.telefonia.compraAbiertaHasta = 0L
        val otra = nueva()
        assertNotNull(otra.adelantarSaldo(25, t0 + 35_000))
        assertNotNull(otra.transferir("51234567", 25, "4821".toCharArray(), t0 + 35_000))
        assertEquals(true, otra.ventanaAbierta(t0 + 35_000))
    }

    @Test fun ningunaConsultaNiMenu133ConLaVentanaAbierta() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val t = nueva()
        // El menú *133# abierto en el marcador también abre la ventana.
        org.arviko.connect.telefonia.VentanaEtecsa.abrir(app)
        org.junit.Assert.assertTrue(org.arviko.connect.telefonia.VentanaEtecsa.abierta(app))
        t.consultar(org.arviko.connect.core.model.TipoConsulta.SALDO, "*222#")
        assertNull(t.enCurso)
        assertEquals(org.arviko.connect.telefonia.VentanaEtecsa.TEXTO, t.aviso)
        assertNotNull(t.comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#"))
        // Pasado el minuto (tiempo real), la consulta sí sale.
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(61))
        org.junit.Assert.assertFalse(org.arviko.connect.telefonia.VentanaEtecsa.abierta(app, System.currentTimeMillis() + 61_000))
    }

    @Test fun losMenusDeDineroYElCambioDeClaveRespetanLaVentana() {
        val t = nueva()
        assertNull(t.marcarMenuDinero("*234#"))          // abre el menú y la ventana
        assertNotNull(t.marcarMenuDinero("*234#"))       // el segundo, no
        org.junit.Assert.assertFalse(t.cambiarClave("1234".toCharArray(), "5678".toCharArray()))
        assertNotNull(t.comprar("voz-40", "Voz 40 min", 4000, "*133*2*1#"))
    }

    @Test fun marcarCompraDejaLaVentanaEnDisco() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        org.arviko.connect.telefonia.marcarCompra(app, "*133*2*1#", null)
        org.arviko.connect.telefonia.compraAbiertaHasta = 0L // Android cerró ARVIKO
        org.junit.Assert.assertTrue(org.arviko.connect.telefonia.VentanaEtecsa.abierta(app))
    }
}
