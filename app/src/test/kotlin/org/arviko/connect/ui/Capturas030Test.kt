package org.arviko.connect.ui

import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.datos.Alertas
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.Logro
import org.arviko.connect.datos.Logros
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.SesionPasada
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.widget.WidgetSaldo
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Capturas de 0.3.0 con datos INVENTADOS, en 360 dp y tema oscuro. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h800dp-xhdpi")
class Capturas030Test {
    @get:Rule val regla = createComposeRule()
    private val oscuro = AjustesApariencia(modo = ModoTema.OSCURO)
    private val c = RuntimeEnvironment.getApplication()
    private val dir = File("build/capturas-030").apply { mkdirs() }

    @After fun limpiar() = RepositorioConsultas.ponerParaPruebas(null)

    private fun png(nombre: String, b: Bitmap) = File(dir, "$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun guardar(nombre: String) {
        regla.mainClock.advanceTimeBy(1500)
        png(nombre, regla.onRoot().captureToImage().asAndroidBitmap())
    }

    private fun pieza(nombre: String, contenido: @Composable () -> Unit) {
        regla.mainClock.autoAdvance = false
        regla.setContent {
            ConnectTheme(oscuro) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { contenido() }
                }
            }
        }
        guardar(nombre)
    }

    private fun conDatos(cup: String) {
        val base = Room.inMemoryDatabaseBuilder(c, BaseConnect::class.java).allowMainThreadQueries().build()
        val ahora = System.currentTimeMillis()
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "*222#",
                respuesta = "Saldo: $cup CUP. Datos: 1.38 GB. Voz: 44:52:10. SMS: 1870. Linea activa hasta 23-10-27.", fechaMs = ahora))
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "PROXIMA_RECARGA", codigo = "*222*732#",
                respuesta = "Ud ha alcanzado el monto de recarga permitido de 360 CUP. Puede recargar posterior al dia " +
                    java.time.format.DateTimeFormatter.ofPattern("dd-MM-yy").format(LocalDate.now().plusDays(17)), fechaMs = ahora))
        }
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") }, comprasDao = base.compras()))
    }

    @Test fun inicioConFranjaYAlcance() {
        conDatos("250.00")
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, oscuro) }
        guardar("1-inicio-franja-recarga")
    }

    @Test fun inicioConNautaAbajo() {
        conDatos("30.00")
        org.arviko.connect.nauta.SesionNauta.guardar(c, org.arviko.connect.datos.CuentaNauta("a", "prueba1@nauta.com.cu", "Móvil",
            org.arviko.connect.datos.TipoCuenta.WIFI, null, null), null)
        org.arviko.connect.datos.ContadorSesion.iniciar(c, titulo = "Conectado con Móvil", alias = "Móvil")
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, oscuro) }
        regla.mainClock.advanceTimeBy(1500)
        regla.mainClock.autoAdvance = true
        regla.onNode(androidx.compose.ui.test.hasTestTag("tarjeta-nauta")).performScrollTo()
        repeat(4) { regla.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performTouchInput { swipeUp() } }
        regla.waitForIdle()
        regla.mainClock.autoAdvance = false
        guardar("8-inicio-nauta-abajo")
    }

    @org.junit.After fun limpiarPreferencias() { org.arviko.connect.datos.Preferencias.borrar(c) }

    @Test fun modoSencillo() {
        conDatos("30.00")
        org.arviko.connect.datos.Preferencias.ponerModoSencillo(c, true)
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, oscuro) }
        guardar("9-modo-sencillo")
    }

    @Test fun inicioOcultoYProximosDias() {
        conDatos("30.00")
        org.arviko.connect.datos.Preferencias.ponerOcultarMontos(c, true)
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, oscuro) }
        guardar("10-inicio-oculto")
        regla.mainClock.autoAdvance = true
        regla.onNode(androidx.compose.ui.test.hasTestTag("proximos-dias")).performScrollTo()
        regla.waitForIdle()
        regla.mainClock.autoAdvance = false
        guardar("11-proximos-dias")
    }

    @Test fun comprobante() {
        png("12-comprobante", imagenComprobante(Comprobante(120_00, "5*****67", 1_765_460_000_000L), org.arviko.connect.core.designsystem.Traje.NORMAL))
    }

    @Test fun resumenTransferencia() = pieza("13-tu-mes") {
        TarjetaTuMes(ResumenMes(java.time.YearMonth.of(2026, 11), 42, 3, 75_00, 310), false, {})
        androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))
        ConfirmarDeslizando("Transferir 100 CUP ahora", {})
    }

    @Test fun queMeAlcanza() = pieza("2-que-me-alcanza") {
        TarjetaAlcance(queMeAlcanza(30_00, CargadorCatalogo.incluido().planes), {})
    }

    @Test fun widgetArviko() {
        val ancho = (170 * c.resources.displayMetrics.density).toInt()
        val hoja = Bitmap.createBitmap(ancho * 3, ancho, Bitmap.Config.ARGB_8888)
        val lienzo = android.graphics.Canvas(hoja)
        lienzo.drawColor(0xFF1B2333.toInt())
        listOf(Triple(EstadoMascota.TRISTE, "45,50 CUP", Traje.NORMAL), Triple(EstadoMascota.ALEGRE, "250,00 CUP", Traje.GORRA),
            Triple(EstadoMascota.SORPRENDIDO, "820,00 CUP", Traje.CORONA)).forEachIndexed { i, (e, saldo, t) ->
            val v = WidgetSaldo.vistaArviko(c, e, WidgetSaldo.caraWidget(e, t), saldo, "Consultado el 10 dic, 09:41")
                .apply(c, FrameLayout(c))
            v.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, ancho, ancho)
            lienzo.save(); lienzo.translate((i * ancho).toFloat(), 0f); lienzo.scale(0.94f, 0.94f, ancho / 2f, ancho / 2f); v.draw(lienzo); lienzo.restore()
        }
        png("3-widget-arviko", hoja)
    }

    @Test fun historialNauta() {
        val z = ZoneId.systemDefault()
        fun s(alias: String, d: LocalDate, h: Int, min: Long) = d.atTime(h, 0).atZone(z).toInstant().toEpochMilli().let { SesionPasada(alias, it, it + min * 60_000) }
        val hoy = YearMonth.now()
        val horas = listOf(320L, 610L, 240L, 905L, 480L, 700L)
        val l = (0..5).flatMap { m ->
            val d = hoy.minusMonths(m.toLong()).atDay(1)
            listOf(s("Móvil", d, 20, horas[m] / 3), s("Casa", d.plusDays(1), 18, horas[m] / 2), s("Móvil", d.plusDays(2), 21, horas[m] / 6))
        }
        pieza("4-historial-nauta") { BloqueHistorialNauta(sesiones = l, hoy = hoy) }
    }

    @Test fun pedirSaldo() {
        NumeroPropio.guardar(c, "51234567")
        pieza("5-pedir-saldo") { HojaPedirSaldo() }
        png("5b-pedir-saldo-tarjeta", tarjetaPedirSaldo("51234567", Traje.GORRA))
    }

    @Test fun avisoVencimiento() {
        Alertas.activarPaquetes(c, true)
        Alertas.ponerDiasAntes(c, 3)
        pieza("6-aviso-vencimiento") { AlertasDeSaldo() }
    }

    @Test fun trajes() {
        Logros.conseguir(c, Logro.PRIMERA_CONSULTA, avisar = false)
        Logros.conseguir(c, Logro.PRIMERA_RECARGA, avisar = false)
        Logros.conseguir(c, Logro.PRIMERA_COMPRA, avisar = false)
        org.arviko.connect.datos.Trajes.elegir(c, Traje.GAFAS)
        regla.mainClock.autoAdvance = false
        regla.setContent {
            ConnectTheme(oscuro) {
                androidx.compose.runtime.CompositionLocalProvider(org.arviko.connect.core.designsystem.LocalTraje provides Traje.GAFAS) {
                    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.padding(16.dp)) { ElegirTraje(Logros.conseguidos(c).keys) }
                    }
                }
            }
        }
        guardar("7-trajes")
    }
}
