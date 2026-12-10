package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Assert.assertEquals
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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import org.arviko.connect.datos.UltimosNumeros

/** Capturas de las mejoras (datos INVENTADOS). Van a build/capturas-mejoras/. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h880dp-xhdpi")
class CapturasMejorasTest {
    @get:Rule val regla = createComposeRule()
    private fun guardar(nombre: String) {
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas.dir")?.let { "$it/../capturas-mejoras" } ?: "build/capturas-mejoras").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private val oscuro = AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)

    @After fun limpiar() = RepositorioConsultas.ponerParaPruebas(null)

    @Test fun bienvenidaConSaltar() {
        regla.setContent { ConnectApp(primerArranque = true, aparienciaInicial = oscuro) }
        regla.onNodeWithText("Saltar").assertExists()
        guardar("7-bienvenida-saltar")
    }

    @Test @Config(qualifiers = "+h2400dp") fun ayudaSinInternet() {
        regla.setContent { ConnectApp(Pestana.MAS, oscuro) }
        regla.onAllNodesWithText("Ayuda")[0].performScrollTo().performClick()
        regla.onNodeWithText("Sale «Error Temporal»").performScrollTo().performClick()
        guardar("8-ayuda")
    }

    @Test @Config(qualifiers = "+h3000dp") fun reportarUnFallo() {
        regla.setContent { ConnectApp(Pestana.MAS, oscuro) }
        regla.onNodeWithText("Acerca de").performScrollTo().performClick()
        regla.onNodeWithText("Añadir el registro técnico", substring = true).performScrollTo().assertExists()
        guardar("9-reportar-fallo")
    }

    @Test @Config(qualifiers = "+h1750dp") fun llamadasConUltimos() {
        val app = RuntimeEnvironment.getApplication()
        UltimosNumeros.anotar(app, UltimosNumeros.Tipo.COBRO_REVERTIDO, "51234567")
        UltimosNumeros.anotar(app, UltimosNumeros.Tipo.COBRO_REVERTIDO, "53456789")
        UltimosNumeros.anotar(app, UltimosNumeros.Tipo.OCULTO, "52345678")
        regla.setContent { ConnectApp(Pestana.INICIO, oscuro) }
        regla.onNodeWithText("Llamadas").performScrollTo().performClick()
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Llamar con número oculto (#31#)").fetchSemanticsNodes().isNotEmpty() }
        guardar("6-llamadas-ultimos")
    }

    @Test @Config(qualifiers = "+h2400dp") fun historialConConsejo() {
        val base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java).allowMainThreadQueries().build()
        val hoy = LocalDate.now()
        val zona = ZoneId.systemDefault()
        runBlocking {
            (0 until 10).forEach { i ->
                base.compras().apuntar(CompraApuntada(subId = -1, productoId = "datos-diaria-25", nombre = "Plan Diario 200 MB", centimos = 2500,
                    fechaMs = hoy.withDayOfMonth(1).atTime(8 + i, 0).atZone(zona).toInstant().toEpochMilli()))
            }
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "x", respuesta = "Saldo: 250.00 CUP.", fechaMs = System.currentTimeMillis()))
        }
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") }, comprasDao = base.compras()))
        regla.setContent { ConnectApp(Pestana.MAS, oscuro) }
        regla.onNodeWithText("Historial").performScrollTo().performClick()
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Consejo").fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("Consejo").performScrollTo()
        guardar("10-historial-consejo")
    }
}
