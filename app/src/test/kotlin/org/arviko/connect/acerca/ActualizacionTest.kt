package org.arviko.connect.acerca

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ActualizacionTest {
    private val sha = "a".repeat(64)
    private fun json(codigo: Int, url: String = "https://arviko-app.github.io/connect/ARVIKO-Connect-0.2.0.apk") =
        """{"versionCode":$codigo,"versionName":"0.2.0","url":"$url","notas":"Mejoras","sha256":"$sha"}"""

    @Test fun sinPublicar() = assertEquals(EstadoActualizacion.SinPublicar, Actualizacion.interpretar(404, null, 1))
    @Test fun alDia() = assertEquals(EstadoActualizacion.AlDia, Actualizacion.interpretar(200, json(1), 1))
    @Test fun nueva() {
        val r = Actualizacion.interpretar(200, json(2), 1)
        assertTrue(r is EstadoActualizacion.Nueva)
        assertEquals("0.2.0", (r as EstadoActualizacion.Nueva).v.nombre)
    }
    @Test fun enlaceAjenoNoSeOfrece() {
        assertTrue(Actualizacion.interpretar(200, json(2, "https://otra-web.com/a.apk"), 1) is EstadoActualizacion.NoSePudo)
        assertTrue(Actualizacion.interpretar(200, json(2, "http://arviko-app.github.io/a.apk"), 1) is EstadoActualizacion.NoSePudo)
        assertFalse(Actualizacion.enlaceSeguro("https://arviko-app.github.io/../x"))
        assertFalse(Actualizacion.enlaceSeguro("https://arviko-app.github.io.evil.com/x"))
    }
    @Test fun basura() = assertTrue(Actualizacion.interpretar(200, "<html>", 1) is EstadoActualizacion.NoSePudo)
}
