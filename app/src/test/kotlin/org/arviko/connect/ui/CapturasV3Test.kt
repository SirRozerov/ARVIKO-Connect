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
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Capturas v3 (datos INVENTADOS): Inicio con Saldo/Bono/Recarga, historial desplegable y Nauta. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h880dp-xhdpi")
class CapturasV3Test {
    @get:Rule val regla = createComposeRule()
    private fun guardar(nombre: String) {
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas.dir")?.let { "$it/../capturas-v3" } ?: "build/capturas-v3").apply { mkdirs() }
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
        regla.onNodeWithContentDescription("Consultar bono").assertExists()
        regla.onNodeWithContentDescription("Consultar recarga").assertExists()
        guardar(nombre)
    }

    @Test @Config(qualifiers = "w360dp-h640dp") fun bolsaDiariaSinEmpezar() {
        val base = conDatos()
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "DATOS", codigo = "*222*328#",
                respuesta = "Tarifa: No activa. Diaria: 200 MB no activos. toDus: 1024.00 MB no activos. Datos: 829.55 MB validos 21 dias.",
                fechaMs = System.currentTimeMillis() + 1))
        }
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText(" · sin empezar").fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("Bolsa Diaria").assertExists()
        regla.onNodeWithText("200 MB").assertExists()
        guardar("inicio-bolsa-diaria-360")
    }

    @Test @Config(qualifiers = "w360dp-h640dp") fun bolsaDiariaEnUso() {
        val base = conDatos()
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "DATOS", codigo = "*222*328#",
                respuesta = "Tarifa: No activa. Diaria: 194 MB validos 24 horas. toDus: 1024.00 MB no activos. Datos: 829.39 MB validos 21 dias.",
                fechaMs = System.currentTimeMillis() + 1))
        }
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText(" · 24 h").fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("Bolsa Diaria").assertExists()
        regla.onNodeWithText("194 MB").assertExists()
        guardar("inicio-bolsa-diaria-en-uso-360")
    }

    @Test fun sinBolsaNoSaleElBloque() {
        val base = conDatos()
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "DATOS", codigo = "*222*328#",
                respuesta = "Tarifa: No activa. toDus: 1024.00 MB no activos. Datos: 829.55 MB validos 21 dias.", fechaMs = System.currentTimeMillis() + 1))
        }
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Bono").fetchSemanticsNodes().isNotEmpty() }
        regla.waitForIdle()
        regla.onNodeWithText("Bolsa Diaria").assertDoesNotExist()
    }

    @Test fun inicioOscuro() = inicio(ModoTema.OSCURO, "inicio-con-datos-oscuro")
    @Test fun inicioClaro() = inicio(ModoTema.CLARO, "inicio-con-datos-claro")
    @Test @Config(qualifiers = "w360dp-h640dp") fun inicioPequeno() = inicio(ModoTema.OSCURO, "inicio-360x640")

    @Test @Config(qualifiers = "+h1400dp") fun historialCerradoYAbierto() {
        conDatos()
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.onNodeWithText("Historial").assertExists()
        guardar("mas-historial-cerrado")
        regla.onNodeWithText("Historial").performClick()
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Ver todo (", substring = true).fetchSemanticsNodes().isNotEmpty() }
        guardar("mas-historial-abierto")
    }

    @Test fun nautaPideUbicacion() {
        val app = RuntimeEnvironment.getApplication()
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        val red = org.robolectric.shadows.ShadowNetwork.newInstance(7)
        val caps = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
        shadowOf(cm).addNetwork(red, org.robolectric.shadows.ShadowNetworkInfo.newInstance(
            android.net.NetworkInfo.DetailedState.CONNECTED, android.net.ConnectivityManager.TYPE_WIFI, 0, true, android.net.NetworkInfo.State.CONNECTED))
        shadowOf(cm).setNetworkCapabilities(red, caps)
        runBlocking {
            BaseConnect.de(app).cuentas().guardar(org.arviko.connect.datos.CuentaNauta("a", "prueba1@nauta.com.cu", "Móvil",
                org.arviko.connect.datos.TipoCuenta.WIFI, ByteArray(12), ByteArray(16)))
        }
        regla.setContent { ConnectApp(Pestana.NAUTA, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.waitUntil(5_000) { regla.onAllNodesWithText(textoWifi(EstadoWifi.SinPermiso)).fetchSemanticsNodes().isNotEmpty() }
        regla.onNodeWithText("Permitir").assertExists()
        guardar("nauta-lista-oscuro")
    }

    @Test fun avisoVersionCada3hPorDefectoYSinRomperLoGuardado() {
        val app = RuntimeEnvironment.getApplication()
        org.junit.Assert.assertEquals(3, org.arviko.connect.acerca.AvisoVersion.horas(app))
        // Lo guardado por la versión anterior (activo y solo Wi-Fi) se respeta; un valor raro vuelve a 3 h.
        app.getSharedPreferences("versiones", android.content.Context.MODE_PRIVATE).edit()
            .putBoolean("activo", false).putBoolean("solo_wifi", true).putInt("horas", 5).commit()
        org.junit.Assert.assertEquals(3, org.arviko.connect.acerca.AvisoVersion.horas(app))
        org.junit.Assert.assertFalse(org.arviko.connect.acerca.AvisoVersion.activo(app))
        org.junit.Assert.assertTrue(org.arviko.connect.acerca.AvisoVersion.soloWifi(app))
    }

    @Test @Config(qualifiers = "+h2400dp") fun actualizarYAcercaDe() {
        RuntimeEnvironment.getApplication().getSharedPreferences("versiones", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        regla.setContent { ConnectApp(Pestana.MAS, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        regla.onNodeWithText("Buscar actualizaciones", substring = true).performScrollTo()
        // La tarjeta ya no lleva interruptores.
        regla.onNodeWithText("Avisarme de versiones nuevas").assertDoesNotExist()
        guardar("actualizar-tarjeta")
        regla.onAllNodesWithText("Acerca de")[0].performScrollTo().performClick()
        regla.onNodeWithText("Avisarme de versiones nuevas").performScrollTo()
        regla.onNodeWithText("3 h").assertExists()
        regla.onNodeWithText("Solo con Wi-Fi").assertExists()
        regla.onNodeWithText("Versiones nuevas").performScrollTo()
        guardar("actualizar-acerca-de")
    }
}
