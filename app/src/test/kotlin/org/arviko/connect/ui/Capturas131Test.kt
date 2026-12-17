package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Capturas de la 1.3.1 (datos INVENTADOS): Inicio arriba y abajo del todo, en claro y oscuro, 360×640 y 412×915. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h640dp-xhdpi")
class Capturas131Test {
    @get:Rule val regla = createComposeRule()
    private fun guardar(nombre: String) {
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas131.dir") ?: "build/capturas-131").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @After fun limpiar() = RepositorioConsultas.ponerParaPruebas(null)

    private fun conDatos(): BaseConnect {
        val base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java).allowMainThreadQueries().build()
        val ahora = System.currentTimeMillis()
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "*222#",
                respuesta = "Saldo: 250.00 CUP. Datos: 1.38 GB. Voz: 44:52:10. SMS: 1870. Linea activa hasta 23-10-27.", fechaMs = ahora))
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "BONO", codigo = "*222*266#", respuesta = "Bono: 120.00 CUP vence 20-12-26.", fechaMs = ahora))
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "PROXIMA_RECARGA", codigo = "*222*732#",
                respuesta = "Ud ha alcanzado el monto de recarga permitido de 360 CUP. Puede recargar posterior al dia 27-12-26", fechaMs = ahora))
            (0 until 12).forEach { i ->
                base.compras().apuntar(CompraApuntada(subId = -1, productoId = "datos-diaria-25", nombre = "Plan Diario 200 MB", centimos = 2500,
                    fechaMs = ahora - (i + 1) * 3_600_000L))
            }
        }
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") }, comprasDao = base.compras()))
        return base
    }

    private fun inicio(modo: ModoTema, nombre: String) {
        conDatos()
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(modo = modo, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("1,38 GB").fetchSemanticsNodes().isNotEmpty() }
        guardar("$nombre-arriba")
        regla.onNodeWithText("Próximos días").performScrollTo()
        repeat(6) { regla.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f) } }
        guardar("$nombre-abajo")
    }

    @Test fun claro360() = inicio(ModoTema.CLARO, "claro-360")
    @Test fun oscuro360() = inicio(ModoTema.OSCURO, "oscuro-360")
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun claro412() = inicio(ModoTema.CLARO, "claro-412")
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun oscuro412() = inicio(ModoTema.OSCURO, "oscuro-412")
}
