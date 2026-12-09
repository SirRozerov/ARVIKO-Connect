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
    @org.junit.Before fun limpio() { org.arviko.connect.telefonia.RegistroTecnico.olvidarUssd() }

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
}
