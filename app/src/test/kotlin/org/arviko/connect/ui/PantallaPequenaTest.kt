package org.arviko.connect.ui

import android.Manifest
import android.graphics.Bitmap
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.core.designsystem.escalaPantalla
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Capturas con datos INVENTADOS en teléfonos pequeños, con letra grande y «Reducir animaciones». */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class PantallaPequenaTest {
    @get:Rule val regla = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()

    @After fun limpiar() = RepositorioConsultas.ponerParaPruebas(null)

    @Test fun soloSeEscalanLasPantallasPequenas() {
        assertEquals(1f, escalaPantalla(411, 891))
        assertEquals(1f, escalaPantalla(496, 1097))
        assertEquals(1f, escalaPantalla(1097, 496))
        assertEquals(0.9f, escalaPantalla(360, 800))
        assertEquals(0.82f, escalaPantalla(320, 568))
    }

    @Test @Config(qualifiers = "es-w320dp-h568dp-xhdpi") fun p320() = capturar("320x568", 1f)
    @Test @Config(qualifiers = "es-w320dp-h568dp-xhdpi") fun p320LetraDoble() = capturar("320x568", 2f)
    @Test @Config(qualifiers = "es-w360dp-h640dp-xhdpi") fun p360() = capturar("360x640", 1.3f)
    @Test @Config(qualifiers = "es-w360dp-h800dp-xhdpi") fun p360alto() = capturar("360x800", 1.3f)
    @Test @Config(qualifiers = "es-w411dp-h891dp-xhdpi") fun p411() = capturar("411x891", 1f)
    @Test @Config(qualifiers = "es-w496dp-h1097dp-xhdpi") fun p496() = capturar("496x1097", 1f)

    private fun capturar(nombre: String, letra: Float) {
        RuntimeEnvironment.setFontScale(letra)
        shadowOf(app).grantPermissions(Manifest.permission.READ_PHONE_STATE)
        shadowOf(app.getSystemService(TelephonyManager::class.java)).setActiveModemCount(2)
        shadowOf(app.getSystemService(SubscriptionManager::class.java)).setActiveSubscriptionInfos(
            SubscriptionInfoBuilder.newBuilder().setId(1).setSimSlotIndex(0).setDisplayName("Cubacel").buildSubscriptionInfo(),
            SubscriptionInfoBuilder.newBuilder().setId(2).setSimSlotIndex(1).setDisplayName("DPEDPE").buildSubscriptionInfo())
        val base = Room.inMemoryDatabaseBuilder(app, BaseConnect::class.java).allowMainThreadQueries().build()
        val repo = RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") }, comprasDao = base.compras())
        RepositorioConsultas.ponerParaPruebas(repo)
        var telefonia: Telefonia? = null
        regla.setContent {
            val alcance = rememberCoroutineScope()
            val t = androidx.compose.runtime.remember { Telefonia(app, repo, alcance).also { telefonia = it } }
            ConnectTheme(AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) {
                CompositionLocalProvider(LocalTelefonia provides t) {
                    Surface(Modifier.fillMaxSize()) {
                        PantallaInicio({}, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp))
                    }
                }
            }
        }
        val sub = telefonia!!.sim!!.subId
        runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = sub, tipo = "SALDO", codigo = "*222#",
                respuesta = "Saldo: 0.01 CUP. Datos: 0 MB. Voz: 01:00:00. SMS: 70. Linea activa hasta 23-10-27 vence 14-01-27.", fechaMs = System.currentTimeMillis()))
        }
        regla.runOnIdle {
            telefonia!!.resultado = ResultadoConsulta(TipoConsulta.BONO, true, "Tu bono es de 297 MB", "Bono: 297 MB vence 15-01-27.")
        }
        regla.mainClock.advanceTimeBy(500)
        regla.onNodeWithTag("sim-1").assertIsDisplayed()
        regla.onNodeWithTag("sim-2").assertIsDisplayed()
        regla.onNodeWithText("Ver respuesta de ETECSA").assertIsDisplayed()
        val carpeta = File(System.getProperty("capturas.dir"), "pantalla-pequena").apply { mkdirs() }
        File(carpeta, "$nombre-letra$letra.png").outputStream().use {
            regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
