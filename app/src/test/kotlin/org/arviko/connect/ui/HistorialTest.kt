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

/** Historial con datos INVENTADOS para la prueba. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h2000dp-xhdpi")
class HistorialTest {
    @get:Rule val regla = createComposeRule()
    private val zona = ZoneId.of("America/Havana")
    private fun ms(d: LocalDate) = d.atTime(10, 0).atZone(zona).toInstant().toEpochMilli()

    @Test fun resumenPorMesConMesesVacios() {
        val hoy = LocalDate.of(2026, 12, 9)
        val compras = listOf(CompraApuntada(subId = 1, productoId = "comb-360", nombre = "Combinado 6 GB", centimos = 36000, fechaMs = ms(hoy)),
            CompraApuntada(subId = 1, productoId = "sms-20", nombre = "20 SMS", centimos = 1500, fechaMs = ms(LocalDate.of(2026, 10, 3))))
        val recargas = listOf(RecargaApuntada(subId = 1, diaEpoca = LocalDate.of(2026, 12, 1).toEpochDay(), importeCup = 360))
        val m = resumenMensual(compras, recargas, hoy, zona)
        assertEquals(6, m.size)
        assertEquals(YearMonth.of(2026, 7), m.first().mes)
        assertEquals(Mes(YearMonth.of(2026, 12), 36000, 36000), m.last())
        assertEquals(1500L, m[3].compras)
        assertEquals(0L, m[4].compras + m[4].recargas)
    }

    @Test fun eventosOrdenadosDelMasNuevo() {
        val e = eventos(
            listOf(ConsultaGuardada(subId = 1, tipo = "SALDO", codigo = "x", respuesta = "Saldo: 12.50 CUP.", fechaMs = 3_000)),
            listOf(CompraApuntada(subId = 1, productoId = "p", nombre = "Plan Diario 200 MB", centimos = 2500, fechaMs = 5_000)),
            emptyList(), zona)
        assertEquals(listOf("Pedido: Plan Diario 200 MB", "Consulta de saldo"), e.map { it.titulo })
        assertEquals("12,50 CUP", e[1].detalle)
        assertEquals("25 CUP", e[0].detalle)
    }

    @Test fun totalesPorTipoYPeriodo() {
        val hoy = LocalDate.of(2026, 12, 9)
        val compras = listOf(
            CompraApuntada(subId = 1, productoId = "comb-360", nombre = "Combinado 6 GB", centimos = 36000, fechaMs = ms(hoy)),
            CompraApuntada(subId = 1, productoId = "sms-20", nombre = "20 SMS", centimos = 1500, fechaMs = ms(LocalDate.of(2026, 11, 3))),
            CompraApuntada(subId = 1, productoId = TRANSFERENCIA, nombre = "Transferencia a 5*****23", centimos = 10000, fechaMs = ms(hoy)))
        val recargas = listOf(RecargaApuntada(subId = 1, diaEpoca = LocalDate.of(2026, 12, 1).toEpochDay(), importeCup = 360))
        assertEquals(listOf("Combinados" to 36000L, "Transferencias" to 10000L, "Recargas" to 36000L),
            totalesPorTipo(compras, recargas, Periodo.MES, hoy, zona))
        assertEquals(1500L, totalesPorTipo(compras, recargas, Periodo.TRES, hoy, zona).toMap()["SMS"])
        assertEquals("Transferencia pedida a 5*****23", eventos(emptyList(), compras, emptyList(), zona).first { it.tipo == TipoEvento.TRANSFERENCIA }.titulo)
    }

    @After fun limpiar() = RepositorioConsultas.ponerParaPruebas(null)

    @Test fun pantallaMovilEnsenaElHistorial() {
        val base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java).allowMainThreadQueries().build()
        val hoy = LocalDate.now()
        runBlocking {
            base.compras().apuntar(CompraApuntada(subId = -1, productoId = "comb-360", nombre = "Combinado 6 GB", centimos = 36000, fechaMs = System.currentTimeMillis()))
            base.compras().apuntar(CompraApuntada(subId = -1, productoId = "datos-diaria-25", nombre = "Plan Diario 200 MB", centimos = 2500,
                fechaMs = ms(hoy.minusMonths(1))))
            base.consultas().anotar(RecargaApuntada(subId = -1, diaEpoca = hoy.minusMonths(2).toEpochDay(), importeCup = 360))
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "x", respuesta = "Saldo: 250.00 CUP.", fechaMs = System.currentTimeMillis()))
        }
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") },
            comprasDao = base.compras()))
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.onNodeWithText("Historial").performScrollTo().performClick()
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Pedido: Combinado 6 GB").fetchSemanticsNodes().isNotEmpty() }
        regla.onNode(androidx.compose.ui.test.hasText("360 CUP") and androidx.compose.ui.test.hasAnySibling(androidx.compose.ui.test.hasText("Total pedido"))).assertExists()
        regla.onNodeWithText("+360 CUP").assertExists()
        // «Repetir compra» abre la confirmación de ARVIKO (no compra sola).
        regla.onAllNodes(androidx.compose.ui.test.hasContentDescription("Repetir compra"))[0].performClick()
        regla.onNodeWithText("¿Comprar", substring = true).assertExists()
        regla.onNodeWithText("Cancelar").performClick()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "historial.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
