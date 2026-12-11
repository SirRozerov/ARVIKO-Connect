package org.arviko.connect.ui

import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RegistroTecnico
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.telefonia.VentanaEtecsa
import org.arviko.connect.telefonia.compraAbiertaHasta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Fallo de un probador (11 dic 2026): tras comprar, Saldo/Bono/Recarga no hacían nada y no decían por qué. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EsperaTrasCompraTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private var enviados = 0

    @Before fun limpio() {
        RegistroTecnico.olvidarUssd(); compraAbiertaHasta = 0L; enviados = 0
        app.getSharedPreferences("bloqueo_dinero", 0).edit().clear().commit()
    }

    private fun telefonia(enviar: suspend (Int, String) -> RespuestaUssd = { _, _ -> enviados++; RespuestaUssd.Correcta("Saldo: 10.00 CUP.") }) =
        Telefonia(app, RepositorioConsultas(BaseConnect.de(app).consultas(), enviar), CoroutineScope(Dispatchers.Unconfined))

    private fun hasta(cond: () -> Boolean) {
        val fin = System.currentTimeMillis() + 5_000
        while (!cond() && System.currentTimeMillis() < fin) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(20) }
    }

    @Test fun trasComprarLaConsultaEsperaConCuentaAtrasYLuegoSale() {
        val t = telefonia()
        assertNull(t.comprar("diario", "Plan Diario 200 MB", 2500, "*133*1*4*1#"))
        compraAbiertaHasta = 0L
        t.consultar(TipoConsulta.SALDO, "*222#")
        assertEquals(0, enviados)
        assertNull(t.enCurso)
        assertTrue(t.segundosDeEspera() in 55..60)
        assertEquals("Espera 42 s: ETECSA aún está terminando la operación anterior. Luego vuelve a tocar.", textoEspera(42))

        ShadowSystemClock.advanceBy(Duration.ofSeconds(61))
        assertEquals(0L, t.segundosDeEspera())
        assertEquals("Al terminar la espera no sale nada solo", 0, enviados)
        t.consultar(TipoConsulta.SALDO, "*222#")
        hasta { enviados == 1 }
        assertEquals(1, enviados)
    }

    @Test fun laEsperaNuncaPasaDeUnMinutoNiTrasReiniciarNiCambiarLaHora() {
        val t0 = 1_700_000_000_000L
        VentanaEtecsa.abrir(app, t0)
        assertTrue(VentanaEtecsa.restanteMs(app, t0 + 7_200_000) in 1..60_000)
        assertTrue(VentanaEtecsa.restanteMs(app, t0 - 600_000) <= 60_000)

        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT,
            Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0) + 1)
        assertEquals(50_000L, VentanaEtecsa.restanteMs(app, t0 + 10_000, reloj = 5_000))
        assertEquals(0L, VentanaEtecsa.restanteMs(app, t0 + 61_000, reloj = 5_000))
        assertEquals("Hora atrasada tras reiniciar: cuenta el tiempo desde el encendido", 40_000L,
            VentanaEtecsa.restanteMs(app, t0 - 300_000, reloj = 20_000))
        assertEquals(0L, VentanaEtecsa.restanteMs(app, t0 - 300_000, reloj = 61_000))
        assertFalse(VentanaEtecsa.abierta(app, t0 + 3_600_000))
    }

    @Test fun mismoEncendidoAunqueElRelojDeArranqueRetroceda() {
        VentanaEtecsa.abrir(app)
        assertEquals(0L, VentanaEtecsa.restanteMs(app, reloj = 0L, ahora = System.currentTimeMillis() + 120_000))
    }

    @Test fun siLaConsultaFallaPorDentroLosBotonesVuelvenAResponder() {
        val t = telefonia { _, _ -> enviados++; throw IllegalStateException("prueba") }
        t.consultar(TipoConsulta.SALDO, "*222#")
        hasta { t.enCurso == null && t.resultado != null }
        assertNull(t.enCurso)
        assertEquals(false, t.resultado?.correcto)
        t.consultar(TipoConsulta.BONO, "*222*266#")
        hasta { enviados == 2 }
        assertEquals(2, enviados)
    }
}
