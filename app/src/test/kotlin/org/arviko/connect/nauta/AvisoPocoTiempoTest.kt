package org.arviko.connect.nauta

import android.app.AlarmManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AvisoPocoTiempoTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val min = 60_000L

    private fun abrirSesion() { app.getSharedPreferences("sesion_nauta_directa", 0).edit().putString("cuenta", "c1").apply() }

    @Test fun decideSegunLoQueQueda() {
        val ahora = 1_000_000_000L
        assertEquals(AvisoPocoTiempo.Decision.Nada, AvisoPocoTiempo.decidir(null, 60, ahora, false))
        assertEquals(AvisoPocoTiempo.Decision.Nada, AvisoPocoTiempo.decidir(ahora + 10 * min, 0, ahora, false))
        assertEquals(AvisoPocoTiempo.Decision.Nada, AvisoPocoTiempo.decidir(ahora + 10 * min, 60, ahora, true))
        assertEquals(AvisoPocoTiempo.Decision.Nada, AvisoPocoTiempo.decidir(ahora - 1, 60, ahora, false))
        assertEquals(AvisoPocoTiempo.Decision.Ahora, AvisoPocoTiempo.decidir(ahora + 59 * min, 60, ahora, false))
        assertEquals(AvisoPocoTiempo.Decision.Luego(ahora + 30 * min), AvisoPocoTiempo.decidir(ahora + 90 * min, 60, ahora, false))
    }

    @Test fun duracionLegible() {
        assertEquals("1 min", AvisoPocoTiempo.textoDuracion(0))
        assertEquals("45 min", AvisoPocoTiempo.textoDuracion(45))
        assertEquals("2 h", AvisoPocoTiempo.textoDuracion(120))
        assertEquals("4 h 50 min", AvisoPocoTiempo.textoDuracion(290))
    }

    @Test fun conMuchoTiempoPonePocaAlarmaYSoloUna() {
        val am = app.getSystemService(AlarmManager::class.java)
        abrirSesion()
        val ahora = System.currentTimeMillis()
        SesionNauta.guardarRestante(app, 3 * 3600, ahora)
        AvisoPocoTiempo.ponerUmbralMin(app, 60)
        AvisoPocoTiempo.reprogramar(app, ahora)
        assertEquals(ahora + 2 * 3600_000L, shadowOf(am).nextScheduledAlarm!!.triggerAtTime)
        AvisoPocoTiempo.cancelar(app)
        assertNull(shadowOf(am).nextScheduledAlarm)
    }

    @Test fun sinSesionNoPoneNada() {
        val am = app.getSystemService(AlarmManager::class.java)
        SesionNauta.guardarRestante(app, 3 * 3600)
        SesionNauta.borrar(app)
        AvisoPocoTiempo.reprogramar(app)
        assertNull(shadowOf(am).nextScheduledAlarm)
    }

    @Test fun apagadoNoPoneAlarma() {
        val am = app.getSystemService(AlarmManager::class.java)
        abrirSesion()
        SesionNauta.guardarRestante(app, 3 * 3600)
        AvisoPocoTiempo.ponerUmbralMin(app, 0)
        assertNull(shadowOf(am).nextScheduledAlarm)
        assertEquals(0, AvisoPocoTiempo.umbralMin(app))
    }

    @Test fun conPocoTiempoAvisaYa() {
        val am = app.getSystemService(AlarmManager::class.java)
        abrirSesion()
        val ahora = System.currentTimeMillis()
        SesionNauta.guardarRestante(app, 20 * 60, ahora)
        AvisoPocoTiempo.ponerUmbralMin(app, 60)
        AvisoPocoTiempo.reprogramar(app, ahora)
        assertNull(shadowOf(am).nextScheduledAlarm)
        assertTrue(app.getSharedPreferences("aviso_poco_tiempo", 0).getBoolean("avisado", false))
        AvisoPocoTiempo.nuevaSesion(app)
        assertTrue(!app.getSharedPreferences("aviso_poco_tiempo", 0).getBoolean("avisado", true))
    }

    @Test fun horaDelRelojEsHoyOMananaSegunHayaPasado() {
        val zona = ZoneId.of("America/Havana")
        val ahora = ZonedDateTime.of(2026, 12, 18, 21, 0, 0, 0, zona).toInstant().toEpochMilli()
        fun a(h: Int, m: Int) = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(AvisoNauta.proximaHora(ahora, h, m, zona)), zona)
        assertEquals(18, a(23, 30).dayOfMonth); assertEquals(23, a(23, 30).hour)
        assertEquals(19, a(6, 15).dayOfMonth); assertEquals(15, a(6, 15).minute)
        assertEquals(19, a(21, 0).dayOfMonth)
    }

    @Test fun avisoPorHoraSeGuardaYSuenaComoHora() {
        val am = app.getSystemService(AlarmManager::class.java)
        AvisoNauta.programarALa(app, 23, 30, cerrarSola = true)
        val (cuando, cierra) = AvisoNauta.actual(app)!!
        assertTrue(cierra)
        assertEquals(cuando, shadowOf(am).nextScheduledAlarm!!.triggerAtTime)
        assertEquals("23:30", app.getSharedPreferences("aviso_nauta", 0).getString("hora", null))
        assertNotNull(cuando)
        AvisoNauta.cancelar(app)
    }
}
