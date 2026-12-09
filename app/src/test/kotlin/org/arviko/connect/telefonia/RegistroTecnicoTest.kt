package org.arviko.connect.telefonia

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Datos inventados. El registro nunca guarda número, PIN, monto ni código de recarga. */
@RunWith(AndroidJUnit4::class)
class RegistroTecnicoTest {
    @Test fun tapaLoPersonal() {
        assertEquals("*133*1*4*1#", RegistroTecnico.tapar("*133*1*4*1#"))
        val t = RegistroTecnico.tapar("*234*1*51234523*1234*100#")
        assertFalse(t.contains("51234523")); assertFalse(t.contains("1234*")); assertFalse(t.contains("100"))
        assertTrue(t.startsWith("*234*1*"))
        assertFalse(RegistroTecnico.tapar("*662*1234567890123456#").contains("1234"))
        assertEquals("*99••••••••", RegistroTecnico.tapar("*9951234523"))
        assertEquals("#31#••••••••", RegistroTecnico.tapar("#31#51234523"))
    }

    @Test fun anotaSinDatosPersonales() {
        val app = RuntimeEnvironment.getApplication()
        RegistroTecnico.iniciar(app); RegistroTecnico.borrar()
        marcarDirecto(app, "*133*1*4*1#", null, "compra")
        val l = RegistroTecnico.lineas().joinToString("\n")
        assertTrue(l, l.contains("compra") && l.contains("*133*1*4*1#"))
        RegistroTecnico.borrar()
    }

    /** Caso real (9 dic 2026, «Opción no válida» al comprar 4,5 GB): no se marca encima de una consulta recién hecha. */
    @Test fun esperaTrasUnaConsulta() {
        RegistroTecnico.ussdTerminada(contesto = true)
        assertTrue(esperaAntesDeMarcar() > 0)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(5))
        assertEquals(0L, esperaAntesDeMarcar())
        // Sin respuesta, la sesión puede seguir abierta: un minuto.
        RegistroTecnico.ussdTerminada(contesto = false)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(30))
        assertTrue(esperaAntesDeMarcar() in 1L..30L)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(31))
        assertEquals(0L, esperaAntesDeMarcar())
    }
}
