package org.arviko.connect.ui

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.HistorialNauta
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.SesionPasada
import org.arviko.connect.datos.TipoCuenta
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSubscriptionManager.SubscriptionInfoBuilder
import java.io.File
import java.time.LocalDate

/** Toda la app, con datos INVENTADOS, en un teléfono de 360 × 800. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h800dp-xhdpi")
class GaleriaDisenoTest {
    @get:Rule val regla = createAndroidComposeRule<ComponentActivity>()
    private val app get() = RuntimeEnvironment.getApplication()
    private val negro = AjustesApariencia(ModoTema.OSCURO, reducirAnimaciones = true, negroPuro = true)
    private val dia = 24 * 3_600_000L

    @Before fun datos() {
        // Estas capturas van a la web y al README: sin el traje de la fecha en que se saquen.
        app.getSharedPreferences(org.arviko.connect.datos.FechasEspeciales.ARCHIVO, Context.MODE_PRIVATE).edit().putBoolean("activas", false).commit()
        shadowOf(app).grantPermissions(Manifest.permission.READ_PHONE_STATE)
        shadowOf(app.getSystemService(TelephonyManager::class.java)).setActiveModemCount(1)
        shadowOf(app.getSystemService(SubscriptionManager::class.java)).setActiveSubscriptionInfos(
            SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setDisplayName("Cubacel").buildSubscriptionInfo())
        shadowOf(app.getSystemService(TelephonyManager::class.java)).setTelephonyManagerForSubscriptionId(1, app.getSystemService(TelephonyManager::class.java))
        val base = Room.inMemoryDatabaseBuilder(app, BaseConnect::class.java).allowMainThreadQueries().build()
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") },
            comprasDao = base.compras()))
        val ahora = System.currentTimeMillis()
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = 1, tipo = "SALDO", codigo = "*222#",
                respuesta = "Saldo: 486.50 CUP. Datos: 3.2 GB. Voz: 01:14:00. SMS: 85. Linea activa hasta 23-10-27 vence 14-01-27.", fechaMs = ahora - 60_000))
            base.consultas().guardar(ConsultaGuardada(subId = 1, tipo = "BONO", codigo = "*222*266#", respuesta = "Bono: 297 MB vence 15-01-27.", fechaMs = ahora - 60_000))
            base.consultas().anotar(RecargaApuntada(subId = 1, diaEpoca = LocalDate.now().minusDays(9).toEpochDay(), importeCup = 500))
            base.compras().apuntar(CompraApuntada(subId = 1, productoId = "transferencia", nombre = "Transferencia a •••45", centimos = 5_000, fechaMs = ahora - 2 * dia))
        }
        runBlocking {
            val cuentas = BaseConnect.de(app).cuentas()
            cuentas.guardar(CuentaNauta("a", "prueba1@nauta.com.cu", "Casa", TipoCuenta.WIFI, ByteArray(12), ByteArray(16)))
            cuentas.guardar(CuentaNauta("b", "prueba2@nauta.co.cu", "Trabajo", TipoCuenta.HOGAR, ByteArray(12), ByteArray(16)))
        }
        HistorialNauta.anadir(app, listOf(SesionPasada("Casa", ahora - 3 * dia, ahora - 3 * dia + 5_400_000), SesionPasada("Trabajo", ahora - dia, ahora - dia + 2_700_000)))
    }

    @After fun limpiar() {
        RepositorioConsultas.ponerParaPruebas(null)
        runBlocking { BaseConnect.de(app).cuentas().let { it.borrar("a"); it.borrar("b") } }
        ContadorSesion.terminar(app)
        org.arviko.connect.datos.FechasEspeciales.borrar(app)
        listOf("sesion_nauta_directa", HistorialNauta.ARCHIVO).forEach { app.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
    }

    private fun guardar(nombre: String) {
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas", "diseno").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun abrir(p: Pestana, a: AjustesApariencia = negro) = regla.setContent { ConnectApp(p, a) }
    private fun esperar(texto: String) = regla.waitUntil(5_000) { regla.onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun inicio() { abrir(Pestana.INICIO); esperar("297 MB"); guardar("1-inicio") }
    @Test fun inicioClaro() { abrir(Pestana.INICIO, negro.copy(modo = ModoTema.CLARO)); esperar("297 MB"); guardar("1-inicio-claro") }
    @Test fun inicioCristal() { abrir(Pestana.INICIO, negro.copy(cristal = true)); esperar("297 MB"); guardar("1-inicio-cristal") }

    @Test fun comprarConPlanElegido() {
        abrir(Pestana.COMPRAR); guardar("2-comprar")
        regla.onNodeWithText("SMS").performClick()
        regla.onAllNodesWithText("SMS", substring = true).let { nodos ->
            val fila = nodos.fetchSemanticsNodes().indices.last { nodos[it].fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsProperties.Selected) }
            nodos[fila].performClick()
        }
        guardar("2-comprar-elegido")
        regla.onNodeWithTag("barra-comprar").assertIsDisplayed()
        regla.onNodeWithText("Voz").performClick()
        regla.waitForIdle()
        regla.onNodeWithTag("barra-comprar").assertDoesNotExist()
    }

    @Test fun nauta() { abrir(Pestana.NAUTA); esperar("Casa"); guardar("3-nauta") }

    @Test fun nautaConectado() {
        app.getSharedPreferences("sesion_nauta_directa", Context.MODE_PRIVATE).edit().putString("cuenta", "a").putString("alias", "Casa").commit()
        org.arviko.connect.nauta.SesionNauta.guardarRestante(app, 4 * 3600 + 1234)
        ContadorSesion.iniciar(app, System.currentTimeMillis() - 3_723_000)
        abrir(Pestana.NAUTA); esperar("Cerrar sesión"); guardar("3-nauta-conectado")
    }

    @Test fun masYSusSecciones() {
        abrir(Pestana.MAS); guardar("4-mas")
        listOf("Tu línea", "Historial", "Apariencia", "Seguridad y privacidad", "Alertas y permisos", "Conexión", "Tus datos", "Logros", "Ayuda",
            "Información y códigos", "Acerca de").forEach { s ->
            regla.onAllNodes(hasText(s) and hasClickAction())[0].performClick()
            guardar("4-mas-" + s.lowercase().replace(' ', '-'))
            regla.onNodeWithContentDescription("Volver").performClick()
            regla.waitForIdle()
        }
    }

    @Test fun menuLateral() {
        abrir(Pestana.INICIO)
        regla.onNodeWithContentDescription("Abrir menú").performClick()
        guardar("5-menu")
    }

    @Test fun hojas() {
        abrir(Pestana.INICIO); esperar("297 MB")
        regla.onNodeWithText("Transferir saldo").performClick()
        esperar("Número Cubacel")
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas", "diseno").apply { mkdirs() }
        val raices = regla.onAllNodes(androidx.compose.ui.test.isRoot())
        File(dir, "6-transferir.png").outputStream().use {
            raices[raices.fetchSemanticsNodes().lastIndex].captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
