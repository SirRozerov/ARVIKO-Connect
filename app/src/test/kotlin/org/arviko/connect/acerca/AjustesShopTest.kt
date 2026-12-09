package org.arviko.connect.acerca

import org.arviko.connect.datos.Bloqueo
import org.arviko.connect.ui.coincideAjuste
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AjustesShopTest {
    @Test fun pinSeGuardaDerivadoYSeComprueba() {
        Bloqueo.reiniciar()
        val app = RuntimeEnvironment.getApplication()
        val b = Bloqueo.de(app)
        assertFalse(b.activo)
        assertFalse(b.ponerPin("12".toCharArray()))
        val pin = "4821".toCharArray()
        assertTrue(b.ponerPin(pin))
        assertTrue("el PIN se borra de memoria", pin.all { it == '0' })
        val guardado = app.getSharedPreferences("seguridad", 0).all.values.joinToString()
        assertFalse("el PIN no se guarda en claro", "4821" in guardado)
        assertTrue(b.activo)
        assertFalse(b.comprobar("1111".toCharArray()))
        assertTrue(b.comprobar("4821".toCharArray()))
        b.quitarPin(); assertFalse(b.activo)
    }

    @Test fun seBloqueaAlVolverTrasUnMinuto() {
        Bloqueo.reiniciar()
        val b = Bloqueo.de(RuntimeEnvironment.getApplication())
        b.ponerPin("4821".toCharArray()); b.comprobar("4821".toCharArray())
        assertFalse(b.bloqueada)
        b.alSalir(1_000); b.alVolver(1_000 + 30_000); assertFalse(b.bloqueada)
        b.alSalir(100_000); b.alVolver(100_000 + 61_000); assertTrue(b.bloqueada)
        b.quitarPin()
    }

    @Test fun esperaNoSeSaltaAdelantandoElReloj() {
        assertEquals(30, Bloqueo.esperaRestante(30, fallo = 0, ahora = 0, mono = 5_000, monoAhora = 5_000))
        assertEquals(30, Bloqueo.esperaRestante(30, fallo = 0, ahora = 999_999, mono = 5_000, monoAhora = 5_000))
    }

    @Test fun buscadorIgnoraTildes() {
        assertTrue(coincideAjuste("tema", "Apariencia", "tema oscuro"))
        assertTrue(coincideAjuste("versión", "Acerca de", "version licencias"))
        assertTrue(coincideAjuste("PIN", "Seguridad y privacidad", "pin huella"))
        assertFalse(coincideAjuste("telegram", "Apariencia", "tema oscuro"))
    }

    @Test fun avisoUnaVezPorVersion() {
        assertTrue(AvisoVersion.debeAvisar(0, 2))
        assertFalse(AvisoVersion.debeAvisar(2, 2))
    }

    @Test fun correoSinDatosPersonales() {
        val t = cuerpoCorreo("0.1.0", 34)
        assertTrue("0.1.0" in t && "Android 34" in t)
        assertFalse("@" in t)
    }

    @Test fun correoConRegistroTapado() {
        // Aunque una línea llegara sin tapar, el correo no lleva PIN, número ni código de tarjeta. Datos ficticios.
        val t = cuerpoCorreo("0.2.0", 34, "Xiaomi Redmi", listOf(
            "12:00 transferencia *234*1*51234567*4821*25#", "12:01 recarga *662*1234567890123456#", "12:02 llamada *9951234567"))
        assertTrue("Xiaomi Redmi" in t && "Registro técnico" in t)
        listOf("51234567", "4821", "1234567890123456").forEach { assertFalse(it, it in t) }
    }
}
