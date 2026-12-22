package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h880dp-xhdpi")
class MenuLateralTest {
    @get:Rule val regla = createComposeRule()
    private fun guardar(carpeta: String, nombre: String) {
        regla.waitForIdle()
        val dir = File(System.getProperty("capturas.dir")?.let { "$it/../capturas-v3/$carpeta" } ?: "build/capturas-v3/$carpeta").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun abrir(modo: ModoTema) {
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(modo = modo, reducirAnimaciones = true)) }
        regla.onNodeWithContentDescription("Abrir menú").performClick()
    }

    @Test fun menuOscuroYClaro() {
        abrir(ModoTema.OSCURO)
        listOf("Información útil", "Registro", "Servicios", "Red", "Ayuda", "Portal ETECSA", "Portal Nauta").forEach {
            regla.onNode(hasText(it) and androidx.compose.ui.test.isSelectable()).assertExists()
        }
        guardar("menu-lateral", "menu-oscuro")
    }

    @Test fun menuClaro() { abrir(ModoTema.CLARO); guardar("menu-lateral", "menu-claro") }

    @Test fun seccionAbiertaYVolver() {
        abrir(ModoTema.OSCURO)
        regla.onNodeWithText("Información útil").performClick()
        regla.onNodeWithText("Tarifas comprobadas").performScrollTo().assertIsDisplayed()
        regla.onNodeWithText("Datos útiles").assertExists()
        regla.onNode(hasText("Información útil") and isHeading()).assertExists()
        guardar("menu-lateral", "seccion-informacion")
        regla.onNodeWithContentDescription("Volver").performClick()
        regla.onNodeWithText("Saldo principal").assertExists()
        regla.onNode(hasText("Información útil") and isHeading()).assertDoesNotExist()
    }

    @Test fun servicios() {
        abrir(ModoTema.OSCURO)
        regla.onNodeWithText("Servicios").performClick()
        regla.onNodeWithText("Ambulancia").assertExists()
        regla.onNodeWithText("800 43434 · opción 3").assertExists()
        guardar("servicios", "servicios-oscuro")
        regla.onNodeWithText("Información comercial y atención al cliente").performScrollTo()
        regla.onNodeWithContentDescription("Llamar a Información comercial y atención al cliente, 118").performClick()
        regla.onNodeWithText("Puede tener costo según tu plan", substring = true).assertExists()
        guardar("servicios", "servicios-confirmar")
    }

    @Test fun serviciosClaro() {
        abrir(ModoTema.CLARO)
        regla.onNodeWithText("Servicios").performClick()
        guardar("servicios", "servicios-claro")
    }

    @Test fun redSinYConPermiso() {
        abrir(ModoTema.OSCURO)
        regla.onNodeWithText("Red").performClick()
        regla.onNodeWithText("Para ver la celda a la que estás conectado, permite la ubicación.").assertExists()
        guardar("red", "red-sin-ubicacion-oscuro")
    }

    @Test fun redConPermisoClaro() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.READ_PHONE_STATE)
        abrir(ModoTema.CLARO)
        regla.onNodeWithText("Red").performClick()
        regla.onNodeWithText("Para ver la celda a la que estás conectado, permite la ubicación.").assertDoesNotExist()
        guardar("red", "red-con-ubicacion-claro")
    }

    @Test fun logicaRed() {
        assertEquals("Midiendo la señal…", textoSenal(null))
        assertEquals("Sin señal", textoSenal(Senal(0, -120)))
        assertTrue(textoSenal(Senal(3, -85)).endsWith("· -85 dBm"))
        assertEquals(textoNivel(2), textoSenal(Senal(2, 0)))
        assertEquals(emptyList<String>(), lineasCelda(false, Celda("4G", 1, 2, 3)))
        assertEquals(listOf("Celda: Android no la da ahora mismo"), lineasCelda(true, null))
        assertEquals(listOf("Celda 4G: 123456", "TAC 21", "EARFCN 1650"), lineasCelda(true, Celda("4G", 123456, 21, 1650)))
        assertEquals(listOf("Celda 2G: 77", "LAC 9"), lineasCelda(true, Celda("2G", 77, 9, null)))
        assertEquals(null, valor(Int.MAX_VALUE))
        assertEquals("4G", generacion(android.telephony.TelephonyManager.NETWORK_TYPE_LTE))
        assertEquals("3G", generacion(android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP))
        assertEquals("2G", generacion(android.telephony.TelephonyManager.NETWORK_TYPE_EDGE))
    }

    @Test fun numerosConFuente() {
        assertEquals(listOf("104", "105", "106"), EMERGENCIAS.map { it.marcar })
        assertEquals(listOf("118", "52642266", "113", "114", "140", "80043434"), NUMEROS_ETECSA.map { it.marcar })
        assertTrue((EMERGENCIAS + NUMEROS_ETECSA).all { it.fuente.startsWith("https://") })
    }
}
