package org.arviko.connect.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.TipoCuenta
import org.arviko.connect.nauta.SesionNauta
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Capturas de ARVIKO animado (datos INVENTADOS), en 360 dp. El reloj va a mano para fijar el fotograma. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h800dp-xhdpi")
class ArvikoAnimadoCapturasTest {
    @get:Rule val regla = createComposeRule()
    private val oscuro = AjustesApariencia(modo = ModoTema.OSCURO)

    @After fun limpiar() = RepositorioConsultas.ponerParaPruebas(null)

    private fun guardar(nombre: String, ms: Long = 700) {
        regla.mainClock.advanceTimeBy(ms)
        val dir = File("build/arviko-animado").apply { mkdirs() }
        File(dir, "$nombre.png").outputStream().use { regla.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun conSaldo(cup: String?) {
        val base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java).allowMainThreadQueries().build()
        if (cup != null) runBlocking {
            base.consultas().guardar(ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "*222#",
                respuesta = "Saldo: $cup CUP. Datos: 1.38 GB. Voz: 44:52:10. SMS: 1870. Linea activa hasta 23-10-27.", fechaMs = System.currentTimeMillis()))
        }
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, _ -> RespuestaUssd.Correcta("") }, comprasDao = base.compras()))
    }

    private fun inicio(cup: String?, nombre: String, gamaBaja: Boolean = false) {
        conSaldo(cup)
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, oscuro, gamaBaja = gamaBaja) }
        guardar(nombre, 1500)
    }

    @Test fun saldoSinDato() = inicio(null, "1-saldo-sin-dato-dormido")
    @Test fun saldoTriste() = inicio("45.50", "2-saldo-triste-menos-de-100")
    @Test fun saldoAlegre() = inicio("250.00", "3-saldo-alegre-100-a-500")
    @Test fun saldoSorprendido() = inicio("820.00", "4-saldo-sorprendido-mas-de-500")
    @Test fun gamaBaja() = inicio("250.00", "7-gama-baja-quieto", gamaBaja = true)

    @Test fun nautaConectado() {
        val c = RuntimeEnvironment.getApplication()
        SesionNauta.guardar(c, CuentaNauta("a", "prueba1@nauta.com.cu", "Móvil", TipoCuenta.WIFI, null, null), null)
        SesionNauta.guardarRestante(c, 12L * 3600 + 30 * 60)
        ContadorSesion.iniciar(c, titulo = "Conectado con Móvil")
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.NAUTA, oscuro) }
        guardar("5-nauta-conectado")
    }

    @Test fun celebracion() {
        regla.setContent { ConnectApp(primerArranque = true, aparienciaInicial = oscuro) }
        regla.onNodeWithText("Empezar").performClick()
        regla.mainClock.advanceTimeBy(2000)
        regla.onNodeWithText("Ahora no").performClick()
        regla.mainClock.autoAdvance = false
        guardar("6-celebracion-confeti", 600)
    }
}
