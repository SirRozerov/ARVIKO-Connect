package org.arviko.connect.ui

import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Decisión de Roz (10 dic 2026): ningún USSD sin que la persona toque un botón. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h2300dp-xhdpi")
class NuncaUssdSoloTest {
    @get:Rule val regla = createComposeRule()
    private val enviados = mutableListOf<String>()
    private lateinit var base: BaseConnect

    private fun preparar() {
        val app = RuntimeEnvironment.getApplication()
        org.arviko.connect.telefonia.compraAbiertaHasta = 0L
        shadowOf(app).grantPermissions(android.Manifest.permission.CALL_PHONE, android.Manifest.permission.READ_PHONE_STATE)
        base = Room.inMemoryDatabaseBuilder(app, BaseConnect::class.java).allowMainThreadQueries().build()
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, codigo ->
            enviados += codigo; RespuestaUssd.Correcta("Saldo: 8.96 CUP.")
        }, comprasDao = base.compras()))
    }

    private fun avanzar(ms: Long = 100) { regla.mainClock.advanceTimeBy(ms); Thread.sleep(15) }

    @After fun limpiar() { RepositorioConsultas.ponerParaPruebas(null) }

    @Test fun alAbrirYAlVolverTrasUnaCompraNoSeConsultaNada() {
        preparar()
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("bloqueo_dinero", android.content.Context.MODE_PRIVATE).edit()
            .putLong("refrescar", System.currentTimeMillis() - 120_000).commit()
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(ModoTema.OSCURO, reducirAnimaciones = true)) }
        repeat(60) { avanzar(1_000) }
        assertEquals(emptyList<String>(), enviados)

        regla.onNodeWithText("Toca para ver tu saldo nuevo").assertExists()
        regla.onNodeWithText("Ver saldo").performScrollTo().performClick()
        repeat(100) { if (regla.onAllNodesWithText("Toca para ver tu saldo nuevo").fetchSemanticsNodes().isNotEmpty()) avanzar() }
        repeat(100) { if (enviados.size < 2) avanzar() }
        // Solo tras el toque: el saldo y, detrás, *222*328# para la Bolsa Diaria.
        assertEquals(listOf("*222#", "*222*328#"), enviados)
        regla.onNodeWithText("Toca para ver tu saldo nuevo").assertDoesNotExist()
    }

    @Test fun unAtajoUOtraAppNoConsultanSinToque() {
        preparar()
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.waitForIdle()
        Favoritos.recibir(Intent().putExtra(Favoritos.EXTRA, Favoritos.deConsulta(org.arviko.connect.core.model.TipoConsulta.SALDO)))
        regla.waitForIdle()
        repeat(30) { avanzar(1_000) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("¿Consultar saldo?").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList<String>(), enviados)
    }

    @Test fun tocarAArvikoOLaTarjetaNoConsulta() {
        preparar()
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.waitForIdle()
        val arviko = androidx.compose.ui.test.SemanticsMatcher("ARVIKO tocable") {
            it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == "Saludar a ARVIKO"
        }
        regla.waitUntil(5_000) { regla.onAllNodes(arviko).fetchSemanticsNodes().isNotEmpty() }
        repeat(8) { regla.onAllNodes(arviko)[0].performClick(); regla.mainClock.advanceTimeBy(400) }
        regla.waitForIdle()
        assertTrue("sigue en Inicio", regla.onAllNodes(arviko).fetchSemanticsNodes().isNotEmpty())
        regla.onNodeWithTag("saldo").performClick()
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Lo último que te dijo ETECSA", substring = true).fetchSemanticsNodes().isNotEmpty() }
        repeat(5) { avanzar(1_000) }
        assertEquals(emptyList<String>(), enviados)
    }

    @Test fun widgetAlarmasYArranqueNoConsultan() = runBlocking {
        preparar()
        val app = RuntimeEnvironment.getApplication()
        org.arviko.connect.widget.WidgetSaldo.actualizar(app)
        org.arviko.connect.datos.AvisoRecargaReceptor().onReceive(app, Intent())
        org.arviko.connect.datos.AvisoRecarga.programar(app)
        org.arviko.connect.datos.AlertaPaqueteReceptor().onReceive(app, Intent().putExtra("tipo", "DATOS").putExtra("vence", 0L))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(300)
        assertEquals(emptyList<String>(), enviados)
    }

    @Test fun laVentanitaSoloLeeContadoresDeRed() {
        val raiz = File("src/main/kotlin").takeIf { it.isDirectory } ?: File("app/src/main/kotlin")
        listOf("org/arviko/connect/red/Ventanita.kt", "org/arviko/connect/red/VelocidadServicio.kt").forEach { ruta ->
            val codigo = File(raiz, ruta).readText()
            listOf("Ussd", "Repositorio", "telefonia", "Consulta", "saldo").forEach {
                assertTrue("$ruta no debe mencionar $it", it !in codigo)
            }
        }
    }

    // Que ningún worker, receptor o widget pueda llegar al motor USSD: solo la pantalla abre el repositorio.
    @Test fun soloLaPantallaLlegaAlMotorUssd() {
        val raiz = File("src/main/kotlin").takeIf { it.isDirectory } ?: File("app/src/main/kotlin")
        val fuentes = raiz.walk().filter { it.extension == "kt" }.toList()
        assertTrue(fuentes.isNotEmpty())
        assertEquals(listOf("MotorUssd.kt", "RepositorioConsultas.kt"),
            fuentes.filter { "MotorUssd(" in it.readText() }.map { it.name }.sorted())
        assertEquals(listOf("Telefonia.kt"),
            fuentes.filter { "RepositorioConsultas.de(" in it.readText() }.map { it.name }.sorted())
    }
}
