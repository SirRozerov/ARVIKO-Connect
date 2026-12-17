package org.arviko.connect.datos

import android.app.AlarmManager
import android.content.Context
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.core.model.TipoConsulta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Datos INVENTADOS para la prueba. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Funciones030DatosTest {
    private val c: Context = RuntimeEnvironment.getApplication()
    private val zona = ZoneId.of("America/Havana")
    private fun ms(d: LocalDate, h: Int = 10) = d.atTime(h, 0).atZone(zona).toInstant().toEpochMilli()
    private fun borrarTodo() = java.util.concurrent.Executors.newSingleThreadExecutor().submit { CopiaSeguridad.borrarTodo(c) }.get()

    @Test fun cerrarElContadorApuntaLaSesionConSuAlias() {
        ContadorSesion.iniciar(c, ahora = 1_000_000L, alias = "Casa")
        ContadorSesion.terminar(c, ahora = 1_000_000L + 90 * 60_000)
        val l = HistorialNauta.lista(c)
        assertEquals(1, l.size)
        assertEquals("Casa", l[0].alias)
        assertEquals(90L, l[0].minutos)
        ContadorSesion.terminar(c, ahora = 9_000_000L)
        assertEquals("sin sesión abierta no se apunta nada", 1, HistorialNauta.lista(c).size)
    }

    @Test fun elHistorialNoGuardaUsuarioNiContrasena() {
        ContadorSesion.iniciar(c, ahora = 1_000L, alias = "Mía")
        ContadorSesion.terminar(c, ahora = 61_000L)
        val crudo = c.getSharedPreferences(HistorialNauta.ARCHIVO, Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(crudo.contains("@nauta"))
        assertEquals(setOf("alias", "inicio", "fin"), org.json.JSONArray(crudo).getJSONObject(0).keys().asSequence().toSet())
    }

    @Test fun horasPorMesConTopeDe24h() {
        val l = listOf(
            SesionPasada("A", ms(LocalDate.of(2026, 12, 1)), ms(LocalDate.of(2026, 12, 1), 12)),
            SesionPasada("A", ms(LocalDate.of(2026, 11, 3)), ms(LocalDate.of(2026, 11, 3)) + 30 * 60_000),
            SesionPasada("B", ms(LocalDate.of(2026, 10, 3)), ms(LocalDate.of(2026, 10, 9))),
        )
        val m = HistorialNauta.minutosPorMes(l, YearMonth.of(2026, 12), 3, zona)
        assertEquals(listOf(YearMonth.of(2026, 10) to 1440L, YearMonth.of(2026, 11) to 30L, YearMonth.of(2026, 12) to 120L), m)
    }

    @Test fun historialEnCopiaYBorrarTodo() {
        HistorialNauta.anotar(c, SesionPasada("Casa", 5_000L, 65_000L))
        val copia = kotlinx.coroutines.runBlocking { CopiaSeguridad.reunir(c) }
        val leida = CopiaSeguridad.deJson(CopiaSeguridad.aJson(copia, 0))
        assertEquals(listOf(SesionPasada("Casa", 5_000L, 65_000L)), leida.sesionesNauta)
        borrarTodo()
        assertTrue(HistorialNauta.lista(c).isEmpty())
        assertEquals(1, HistorialNauta.anadir(c, leida.sesionesNauta))
        assertEquals(0, HistorialNauta.anadir(c, leida.sesionesNauta))
    }

    @Test fun borrarTodoConSesionAbiertaNoDejaHistorial() {
        ContadorSesion.iniciar(c, ahora = 1_000L, alias = "Casa")
        borrarTodo()
        assertTrue(HistorialNauta.lista(c).isEmpty())
    }

    @Test fun losTrajesSeDesbloqueanConLogros() {
        assertEquals(Traje.NORMAL, Trajes.elegido(c))
        assertFalse(Trajes.elegir(c, Traje.GAFAS))
        Logros.conseguir(c, Logro.PRIMERA_COMPRA, avisar = false)
        assertTrue(Trajes.elegir(c, Traje.GAFAS))
        assertEquals(Traje.GAFAS, Trajes.elegido(c))
        borrarTodo()
        assertEquals(Traje.NORMAL, Trajes.elegido(c))
        val deLogro = Traje.entries.filterNot { it.deFecha }
        assertTrue(deLogro.all { Trajes.desbloqueado(Traje.NORMAL, emptySet()) && (it == Traje.NORMAL || Trajes.logroDe(it) != null) })
        assertEquals("cada logro da un traje distinto", deLogro.size - 1, deLogro.mapNotNull(Trajes::logroDe).toSet().size)
        assertTrue("los de fecha no se eligen", Traje.entries.filter { it.deFecha }.none { Trajes.elegir(c, it) })
    }

    @Test fun laCaraDelWidgetEsNitidaYPequena() {
        val b = org.arviko.connect.widget.WidgetSaldo.caraWidget(EstadoMascota.TRISTE, Traje.CORONA)
        assertEquals(128, b.width); assertEquals(128, b.height)
        assertEquals("cada píxel ocupa 4×4 sin mezclar", b.getPixel(64, 64), b.getPixel(67, 67))
    }

    @Test fun laTarjetaDePedirSaldoSeDibuja() {
        val b = org.arviko.connect.ui.tarjetaPedirSaldo("51234567", Traje.GORRA)
        assertEquals(720, b.width)
        val dir = java.io.File("build/funciones-030").apply { mkdirs() }
        dir.resolve("pedir-saldo.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun elNumeroPropioSeOlvidaConBorrarTodo() {
        org.arviko.connect.ui.NumeroPropio.guardar(c, "51234567")
        borrarTodo()
        assertNull(org.arviko.connect.ui.NumeroPropio.leer(c))
    }

    @Test fun lineaActivaHastaEnUssdYSms() {
        assertEquals(LocalDate.of(2027, 10, 23), Alertas.lineaActivaHasta("Saldo: 8.96 CUP. Linea activa hasta 23-10-27 vence 20-04-28."))
        assertEquals(LocalDate.of(2027, 10, 23), Alertas.lineaActivaHasta("Saldo principal 110.6 CUP, linea activa hasta 2027-10-23, vence 2028-04-20"))
        assertNull(Alertas.lineaActivaHasta("Saldo: 8.96 CUP."))
        assertNull(Alertas.lineaActivaHasta("Linea activa hasta 31-02-27"))
    }

    @Test fun losDiasAntesSeEligenYSeValidan() {
        assertEquals(2L, Alertas.diasAntes(c))
        Alertas.ponerDiasAntes(c, 5)
        assertEquals(5L, Alertas.diasAntes(c))
        Alertas.ponerDiasAntes(c, 40)
        assertEquals(5L, Alertas.diasAntes(c))
        val vence = LocalDate.of(2027, 1, 20)
        assertEquals(vence.minusDays(5).atTime(9, 0).atZone(zona).toInstant().toEpochMilli(), Alertas.momentoAviso(vence, 5, zona))
    }

    @Test fun cambiarLosDiasMueveLaAlarma() {
        Alertas.activarPaquetes(c, true)
        val vence = LocalDate.now().plusDays(30)
        Alertas.programarVencimiento(c, TipoConsulta.SALDO, vence)
        val am = shadowOf(c.getSystemService(AlarmManager::class.java))
        assertEquals(Alertas.momentoAviso(vence, 2), am.nextScheduledAlarm!!.triggerAtTime)
        Alertas.ponerDiasAntes(c, 7)
        assertEquals(Alertas.momentoAviso(vence, 7), am.nextScheduledAlarm!!.triggerAtTime)
        Alertas.activarPaquetes(c, false)
        assertNull(am.nextScheduledAlarm)
    }

    @Test fun laCopiaSoloAceptaDiasValidos() {
        val ok = CopiaSeguridad.deJson("""{"app":"ARVIKO Connect","version":1,"avisos":{"dias_antes":3}}""")
        assertEquals(mapOf<String, Any>("dias_antes" to 3L), ok.avisos)
        val malo = CopiaSeguridad.deJson("""{"app":"ARVIKO Connect","version":1,"avisos":{"dias_antes":50}}""")
        assertTrue(malo.avisos.isEmpty())
    }
}
