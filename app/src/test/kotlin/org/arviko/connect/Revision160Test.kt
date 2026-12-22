package org.arviko.connect

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.Alertas
import org.arviko.connect.datos.AvisoRecarga
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.Copia
import org.arviko.connect.datos.CopiaSeguridad
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.TipoCuenta
import org.arviko.connect.nauta.AvisoNauta
import org.arviko.connect.nauta.NautaDirecto
import org.arviko.connect.nauta.ResultadoCierre
import org.arviko.connect.nauta.SesionNauta
import org.arviko.connect.red.VelocidadServicio
import org.arviko.connect.telefonia.RegistroTecnico
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.telefonia.Sim
import org.arviko.connect.ui.Telefonia
import org.arviko.connect.ui.telefoniaRetenida
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDate

/** Los 13 errores de la revisión del 22 dic 2026. Datos INVENTADOS. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Revision160Test {
    private val app get() = RuntimeEnvironment.getApplication()
    private val alarmas get() = app.getSystemService(AlarmManager::class.java)
    private val avisos get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val cuenta = CuentaNauta("c1", "prueba@nauta.com.cu", "Mía", TipoCuenta.WIFI, null, null)

    @Before fun limpio() {
        RegistroTecnico.olvidarUssd(); org.arviko.connect.telefonia.compraAbiertaHasta = 0L; VelocidadServicio.porArrancar.set(0)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun quitarPrueba() { RepositorioConsultas.ponerParaPruebas(null); ShadowAlarmManager.setCanScheduleExactAlarms(false) }

    @Test fun elCierreEsExactoConPermisoYNoSePierdeSinEl() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        AvisoNauta.programar(app, 30, cerrarSola = true)
        assertEquals(0L, shadowOf(alarmas).scheduledAlarms.single().windowLengthMs)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        AvisoNauta.programar(app, 45, cerrarSola = true)
        assertTrue(shadowOf(alarmas).scheduledAlarms.single().windowLengthMs != 0L)
    }

    @Test fun elCierreSeReponeTrasReconectar() {
        AvisoNauta.programarALa(app, 23, 30, cerrarSola = true)
        val antes = AvisoNauta.programado(app)!!
        NautaDirecto.olvidar(app)
        assertNull(AvisoNauta.programado(app))
        SesionNauta.guardar(app, cuenta, null)
        AvisoNauta.reponer(app, antes)
        assertEquals(antes, AvisoNauta.programado(app))
        assertEquals(1, shadowOf(alarmas).scheduledAlarms.size)
    }

    @Test fun alCambiarLaHoraElAvisoSigueSuPlan() {
        val ahora = System.currentTimeMillis()
        AvisoNauta.programar(app, 30, cerrarSola = true, ahora = ahora)
        val falta = AvisoNauta.programado(app)!!.cuando - System.currentTimeMillis()
        AvisoNauta.alCambiarHora(app, ahora = ahora - 7_200_000)
        assertEquals(falta.toDouble(), (AvisoNauta.programado(app)!!.cuando - (ahora - 7_200_000)).toDouble(), 2_000.0)
        val zona = java.time.ZoneId.systemDefault()
        AvisoNauta.programarALa(app, 21, 0, cerrarSola = false)
        val ayer = java.time.ZonedDateTime.now(zona).minusDays(1).withHour(10).toInstant().toEpochMilli()
        AvisoNauta.alCambiarHora(app, ahora = ayer)
        val nuevo = java.time.Instant.ofEpochMilli(AvisoNauta.programado(app)!!.cuando).atZone(zona)
        assertEquals(21, nuevo.hour); assertEquals(LocalDate.now(zona).minusDays(1), nuevo.toLocalDate())
    }

    @Test fun conUnArranqueEnCaminoNoSeParaElServicioDesdeFuera() {
        VelocidadServicio.activar(app, true)
        assertEquals(1, VelocidadServicio.porArrancar.get())
        VelocidadServicio.activar(app, false)
        assertNull("stopService antes de startForeground cierra la app", shadowOf(app).nextStoppedService)
        val s = Robolectric.buildService(VelocidadServicio::class.java, shadowOf(app).nextStartedService).create().startCommand(0, 1)
        assertNotNull(shadowOf(s.get()).lastForegroundNotification)
        assertTrue(shadowOf(s.get()).isStoppedBySelf)
        assertEquals(0, VelocidadServicio.porArrancar.get())
    }

    @Test fun ventanitaSinPermisoTambienPasaPorPrimerPlano() {
        app.getSharedPreferences(org.arviko.connect.datos.Preferencias.ARCHIVO, Context.MODE_PRIVATE).edit().putBoolean("ventanita", true).commit()
        VelocidadServicio.iniciar(app)
        val s = Robolectric.buildService(VelocidadServicio::class.java, shadowOf(app).nextStartedService).create().startCommand(0, 1)
        assertNotNull(shadowOf(s.get()).lastForegroundNotification)
    }

    @Test fun laTelefoniaSobreviveAlGiro() {
        val control = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup()
        fun telefonia() = telefoniaRetenida(control.get())
        val antes = telefonia()
        control.recreate()
        assertSame(antes, telefonia())
    }

    @Test fun laCopiaDeOtroTelefonoSeVeEnLaSimDeAqui() {
        val sims = listOf(Sim(7, 1, "A"), Sim(9, 2, "B"))
        assertEquals(9, CopiaSeguridad.simAqui(1, mapOf(1 to 2), sims, 7))
        assertEquals("sin ranura en la copia y con la SIM puesta", 9, CopiaSeguridad.simAqui(9, emptyMap(), sims, 7))
        assertEquals(7, CopiaSeguridad.simAqui(3, emptyMap(), sims, 7))
    }

    @Test fun restaurarDosVecesNoDuplicaRecargas() = runBlocking {
        val copia = Copia(recargas = listOf(RecargaApuntada(subId = 55, diaEpoca = 20_000, importeCup = 360)))
        repeat(2) { CopiaSeguridad.restaurar(app, copia) }
        val r = BaseConnect.de(app).consultas().todasRecargas().single()
        assertTrue(r.subId != 55)
    }

    @Test fun laCopiaLlevaHoraYDiasDelAvisoDeRecarga() = runBlocking {
        val leida = CopiaSeguridad.deJson(CopiaSeguridad.aJson(Copia(avisos = mapOf("recarga_hora" to 18, "recarga_dias_antes" to 2))))
        CopiaSeguridad.restaurar(app, leida)
        assertEquals(18, AvisoRecarga.hora(app)); assertEquals(2, AvisoRecarga.diasAntes(app))
        val rara = CopiaSeguridad.deJson(CopiaSeguridad.aJson(Copia(avisos = mapOf("recarga_hora" to 3))))
        assertTrue(rara.avisos.isEmpty())
    }

    @Test fun alCerrarElFormularioConPinSigueSinCapturas() {
        val bloqueo = org.arviko.connect.datos.Bloqueo.de(app)
        bloqueo.ponerPin("1234".toCharArray())
        try {
            val a = Robolectric.buildActivity(MainActivity::class.java).create().get()
            a.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            a.protegerPantalla()
            assertTrue(a.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        } finally { bloqueo.quitarPin(); org.arviko.connect.datos.Bloqueo.reiniciar() }
    }

    @Test fun laRecargaEsperaSiLaConsultaAnteriorNoTuvoRespuesta() {
        var envios = 0
        val repo = RepositorioConsultas(BaseConnect.de(app).consultas(), { _, _ -> envios++; RespuestaUssd.Correcta("ok") })
        val t = Telefonia(app, repo, CoroutineScope(Dispatchers.Unconfined))
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(5))
        RegistroTecnico.ussdTerminada(contesto = false)
        assertTrue(t.recargar("1234567890123456".toCharArray())!!.contains("consulta anterior"))
        assertEquals(0, envios)
    }

    @Test fun cadaAvisoTieneSuNumero() {
        val fuentes = java.io.File("src/main/kotlin").walk().filter { it.extension == "kt" }.map { it.readText() }.joinToString("\n")
        val ids = Regex("""const val ID(?:_\w+)? = (\d+)""").findAll(fuentes).map { it.groupValues[1] }.toList()
        assertEquals(ids.distinct(), ids)
        assertTrue(ids.size >= 9)
    }

    @Test fun yaCerradaNoSeCuentaComoFallo() {
        assertEquals("La sesión Nauta ya estaba cerrada", NautaDirecto.titulo(ResultadoCierre.YA_CERRADA))
        assertEquals("No se cerró la sesión Nauta", NautaDirecto.titulo(ResultadoCierre.SIN_RED))
    }

    @Test fun elVencimientoAvisaUnaVezPorFecha() {
        Alertas.activarPaquetes(app, true)
        val vence = LocalDate.now().plusDays(1)
        fun avisar(d: LocalDate) { Alertas.programarVencimiento(app, TipoConsulta.DATOS, d); }
        avisar(vence); assertEquals(1, avisos.size())
        app.getSystemService(NotificationManager::class.java).cancelAll()
        avisar(vence); avisar(vence.minusDays(1)); assertEquals(0, avisos.size())
    }

    @Test fun conLasNotificacionesApagadasNoSeDaPorAvisado() {
        Alertas.activarPaquetes(app, true)
        val vence = LocalDate.now().plusDays(1)
        avisos.setNotificationsEnabled(false)
        Alertas.programarVencimiento(app, TipoConsulta.DATOS, vence); assertEquals(0, avisos.size())
        avisos.setNotificationsEnabled(true)
        Alertas.programarVencimiento(app, TipoConsulta.DATOS, vence); assertEquals(1, avisos.size())
    }

    @Test fun activarElAvisoUsaLoYaConsultado() {
        Alertas.activarPaquetes(app, false)
        Alertas.programarVencimiento(app, TipoConsulta.VOZ, LocalDate.now().plusDays(20))
        assertEquals(0, shadowOf(alarmas).scheduledAlarms.size)
        Alertas.activarPaquetes(app, true)
        assertEquals(1, shadowOf(alarmas).scheduledAlarms.size)
    }

    @Test fun elReceptorEscuchaElCambioDeHoraYZona() {
        listOf(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED).forEach { accion ->
            assertTrue(accion, app.packageManager.queryBroadcastReceivers(Intent(accion).setPackage(app.packageName), 0)
                .any { it.activityInfo.name.endsWith("ArranqueReceptor") })
        }
    }
}
