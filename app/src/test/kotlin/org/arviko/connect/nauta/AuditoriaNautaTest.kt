package org.arviko.connect.nauta

import android.app.AlarmManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditoriaNautaTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun redireccionSoloAlPortalOficialPorHttps() {
        val base = "https://secure.etecsa.net:8443/LoginServlet"
        assertEquals("https://secure.etecsa.net:8443/web/online.do", siguienteRedireccion(base, "/web/online.do", 0))
        assertEquals("https://secure.etecsa.net/x", siguienteRedireccion(base, "https://secure.etecsa.net/x", 0))
        // Otro sitio, HTTP o sin destino: no se sigue (ni galletas ni datos salen).
        listOf("https://evil.example/robar", "http://secure.etecsa.net/x", "https://secure.etecsa.net.evil.example/", null, "javascript:alert(1)")
            .forEach { destino -> assertThrows(java.io.IOException::class.java) { siguienteRedireccion(base, destino, 0) } }
        // Bucles: como mucho 5 saltos.
        assertThrows(IllegalArgumentException::class.java) { siguienteRedireccion(base, "/a", 5) }
    }

    @Test fun elAvisoVuelveTrasReiniciar() {
        val am = app.getSystemService(AlarmManager::class.java)
        val ahora = System.currentTimeMillis()
        AvisoNauta.programar(app, 30, cerrarSola = true, ahora = ahora)
        val cuando = AvisoNauta.actual(app)!!.first
        // Reinicio: Android borra las alarmas.
        shadowOf(am).scheduledAlarms.toList().forEach { a -> a.operation?.let { am.cancel(it) } }
        assertNull(shadowOf(am).nextScheduledAlarm)
        var terminado = false
        AvisoNauta.restaurar(app, ahora + 60_000) { terminado = true }
        assertEquals(cuando, shadowOf(am).nextScheduledAlarm!!.triggerAtTime)
        assert(terminado)
        AvisoNauta.cancelar(app)
    }

    @Test fun avisoVencidoSinSesionNoHaceNadaYSeBorra() {
        AvisoNauta.programar(app, 15, cerrarSola = true, ahora = System.currentTimeMillis() - 3_600_000)
        var terminado = false
        AvisoNauta.restaurar(app) { terminado = true }
        assert(terminado)
        assertNull(AvisoNauta.actual(app))
        assertEquals(0L, app.getSharedPreferences("aviso_nauta", 0).getLong("cuando", 0L))
    }
}
