package org.arviko.connect.ui

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onLast
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import kotlinx.coroutines.CompletableDeferred
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.RepositorioDestinatarios
import org.arviko.connect.telefonia.RespuestaUssd
import org.junit.After
import org.junit.Rule
import org.junit.Test
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertContentDescriptionEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * El nuevo Inicio con ETECSA simulada: tocar «Saldo» manda la consulta, enseña «Consultando…» y
 * luego el aviso «Tu saldo es de…». Guarda capturas en capturas/inicio-v2-*.png. Respuestas inventadas
 * para la prueba (la de la recarga es la real, sin datos personales).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h2300dp-xhdpi")
class InicioTest {
    @get:Rule val regla = createComposeRule()

    private val respuestas = mapOf(
        "*222#" to "Saldo: 250.00 CUP. Linea activa hasta 15-01-27.",
        "*222*266#" to "Bono: 120.00 CUP vence 20-12-26.",
        "*222*328#" to "Tarifa: No activa. Diaria: 194 MB validos 24 horas. toDus: 1024.00 MB no activos. Datos: 829.39 MB validos 21 dias.",
        "*234*1*51234523*1234*100#" to "Usted ha transferido 100 CUP al numero 51234523. Saldo principal 150.0 CUP, linea activa hasta 2027-10-23",
        "*222*732#" to "Ud ha alcanzado el monto de recarga permitido de 360 CUP. Puede recargar posterior al dia 27-12-26",
    )

    private var fallo: RespuestaUssd.Fallida? = null
    private val enviados = mutableListOf<String>()
    private lateinit var base: BaseConnect

    private fun preparar(espera: CompletableDeferred<Unit>? = null) {
        base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java).allowMainThreadQueries().build()
        RepositorioDestinatarios.ponerParaPruebas(RepositorioDestinatarios(base.destinatarios()))
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, codigo ->
            enviados += codigo
            espera?.await()
            fallo ?: RespuestaUssd.Correcta(respuestas[codigo] ?: "Respuesta de prueba")
        }, comprasDao = base.compras()))
        regla.mainClock.autoAdvance = false
        regla.setContent { ConnectApp(Pestana.INICIO, AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true)) }
        avanzar()
    }

    // La transferencia deja abierta la ventana de ETECSA en memoria del proceso: sin esto, la siguiente prueba esperaría 60 s.
    @After fun limpiar() {
        RepositorioConsultas.ponerParaPruebas(null); RepositorioDestinatarios.ponerParaPruebas(null)
        org.arviko.connect.telefonia.compraAbiertaHasta = 0L
    }

    private fun avanzar(ms: Long = 100) { regla.mainClock.advanceTimeBy(ms); Thread.sleep(15) }

    private fun esperarTexto(texto: String) {
        repeat(300) {
            if (regla.onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().isNotEmpty()) return
            avanzar()
        }
        regla.onNodeWithText(texto, substring = true).assertExists()
    }

    private fun guardar(nombre: String, nodo: SemanticsNodeInteraction = regla.onRoot()) {
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "inicio-v2-$nombre.png").outputStream().use { nodo.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun reposoSinDatosNoInventaNada() {
        preparar()
        regla.onNodeWithText("¿Cuándo puedo recargar?", substring = true).assertExists()
        // Saldo, Bono, Datos, Minutos y SMS.
        // Sin datos: un estado honesto, sin cifras inventadas.
        regla.onNodeWithText("Toca para consultar tu saldo").assertExists()
        regla.onAllNodesWithText("Sin datos").fetchSemanticsNodes().let { check(it.size == 3) { "${it.size}" } } // Datos, Minutos y SMS
        // Ningún código USSD a la vista.
        check(regla.onAllNodesWithText("*222", substring = true).fetchSemanticsNodes().isEmpty())
        guardar("vacio")
    }

    /** Roz (17 dic 2026): tocar la tarjeta del saldo abre el detalle y no pregunta nada a ETECSA. */
    @Test fun tocarLaTarjetaAbreElDetalleSinConsultar() {
        preparar()
        regla.onNodeWithTag("saldo").performClick()
        esperarTexto("Lo último que te dijo ETECSA")
        check(enviados.isEmpty()) { enviados.toString() }
        regla.onNodeWithContentDescription("Volver").performClick()
        avanzar(); avanzar()
        check(enviados.isEmpty()) { enviados.toString() }
    }

    /** Roz (17 dic 2026): en Inicio, deslizar a la derecha desde el centro abre el menú; hacia arriba no. */
    @Test fun deslizarALaDerechaAbreElMenu() {
        preparar()
        val github = { regla.onAllNodesWithText("Código en GitHub").fetchSemanticsNodes().any { n ->
            n.boundsInRoot.left >= 0f && n.boundsInRoot.right > 0f && n.boundsInRoot.left < 400f } }
        check(!github())
        regla.onNodeWithTag("saldo").performTouchInput { swipeUp() }
        repeat(10) { avanzar() }
        check(!github())
        regla.onNodeWithTag("saldo").performTouchInput { swipeRight(startX = centerX - 80f, endX = centerX + 200f, durationMillis = 300) }
        repeat(20) { avanzar() }
        check(github()) { "el menú no se abrió" }
        check(enviados.isEmpty())
    }

    @Test fun saldoConsultandoYAviso() {
        val espera = CompletableDeferred<Unit>()
        preparar(espera)
        regla.onNodeWithContentDescription("Consultar saldo").performScrollTo().performClick()
        esperarTexto("Preguntando a ETECSA…")
        guardar("consultando")
        espera.complete(Unit)
        esperarTexto("Tu saldo es de 250,00 CUP")
        guardar("aviso-saldo")
        regla.onNodeWithText("Ver respuesta de ETECSA").performClick()
        esperarTexto("Linea activa hasta")
    }

    /** Fallo de Roz (11 dic 2026): la Bolsa Diaria no salía porque ningún botón pedía *222*328#. */
    @Test fun saldoTraeTambienLaBolsaDiaria() {
        preparar()
        regla.onNodeWithContentDescription("Consultar saldo").performScrollTo().performClick()
        esperarTexto("Tu saldo es de 250,00 CUP")
        // *222*328# va detrás en la cola, callada: no cambia el aviso de saldo y el dato queda guardado.
        val consultas = base.consultas()
        var datos: org.arviko.connect.datos.ConsultaGuardada? = null
        val fin = System.currentTimeMillis() + 20_000
        while (datos == null && System.currentTimeMillis() < fin) {
            avanzar(); datos = kotlinx.coroutines.runBlocking { consultas.ultima(-1, "DATOS") }
        }
        val bolsa = bolsaVigente(datos, System.currentTimeMillis())
        org.junit.Assert.assertEquals(org.arviko.connect.core.parser.BolsaDiaria(194L * 1024 * 1024, true, 24), bolsa)
    }


    @Test fun sinSenalDiceQuePasaYOfreceSalida() {
        fallo = RespuestaUssd.Fallida("No hay señal o la red no deja consultar ahora.", org.arviko.connect.telefonia.Salida.MARCADOR)
        preparar()
        regla.onNodeWithContentDescription("Consultar saldo").performScrollTo().performClick()
        esperarTexto("No se pudo consultar")
        regla.onNodeWithText("No hay señal", substring = true).assertExists()
        regla.onNodeWithText("Reintentar").assertExists()
        regla.onNodeWithText("Usar el marcador").assertExists()
        guardar("error-sin-senal")
    }

    @Test fun favoritosAUnToqueYDesdeElAtajo() {
        val c = RuntimeEnvironment.getApplication()
        Favoritos.alternar(c, Favoritos.deConsulta(org.arviko.connect.core.model.TipoConsulta.SALDO))
        Favoritos.alternar(c, Favoritos.dePlan("comb-360"))
        preparar()
        esperarTexto("Tus favoritos")
        guardar("favoritos")
        // Un plan favorito nunca compra directo: abre el resumen.
        regla.onNodeWithText("Combinado 6 GB").performClick()
        esperarTexto("¿Comprar Combinado 6 GB por 360 CUP con la SIM")
        regla.onNodeWithText("Cancelar").performClick()
        repeat(5) { avanzar() }
        // El atajo del icono con la consulta de saldo: solo abre la pregunta; consulta al tocar.
        Favoritos.recibir(android.content.Intent().putExtra(Favoritos.EXTRA, "c:SALDO"))
        esperarTexto("¿Consultar saldo?")
        regla.onAllNodesWithText("Tu saldo es de 250,00 CUP").assertCountEquals(0)
        regla.onAllNodesWithText("Consultar").onLast().performClick()
        esperarTexto("Tu saldo es de 250,00 CUP")
        // Un atajo con algo fuera del catálogo no hace nada.
        Favoritos.recibir(android.content.Intent().putExtra(Favoritos.EXTRA, "p:*133*1*1*1#"))
        org.junit.Assert.assertNull(Favoritos.pendiente)
        Favoritos.alternar(c, "c:SALDO"); Favoritos.alternar(c, "p:comb-360")
    }

    @Test fun etecsaOcupadaNoBorraElUltimoSaldo() {
        preparar()
        regla.onNodeWithContentDescription("Consultar saldo").performScrollTo().performClick()
        esperarTexto("Tu saldo es de 250,00 CUP")
        regla.onNodeWithText("Cerrar").performClick()
        repeat(40) { avanzar() }
        fallo = RespuestaUssd.Fallida(org.arviko.connect.telefonia.ETECSA_OCUPADA)
        regla.onNodeWithContentDescription("Consultar saldo").performScrollTo().performClick()
        esperarTexto("ETECSA está ocupada")
        regla.onNodeWithText("250,00").assertExists()
    }

    @Test fun actualizarTodoLlenaElPanel() {
        preparar()
        regla.onNodeWithContentDescription("Actualizar saldo, bono y datos").performClick()
        esperarTexto("ETECSA respondió: mira abajo cuándo puedes recargar")
        regla.onNodeWithText("Cerrar").performClick()
        repeat(10) { avanzar() }
        esperarTexto("Puedes recargar desde el 28 dic")
        regla.onNodeWithText("250,00").assertExists()
        guardar("panel")
    }

    @Test fun transferenciaPideResumenAntes() {
        preparar()
        regla.mainClock.autoAdvance = true
        regla.waitForIdle()
        regla.mainClock.autoAdvance = false
        regla.onNodeWithText("A otro número Cubacel").performScrollTo().performClick()
        regla.mainClock.autoAdvance = true
        regla.waitUntil(5_000) { regla.onAllNodesWithText("Número Cubacel").fetchSemanticsNodes().isNotEmpty() }
        regla.mainClock.autoAdvance = false
        regla.onNodeWithText("Número Cubacel").performScrollTo().performTextInput("+53 5123 4523")
        regla.onNodeWithText("Monto CUP").performTextInput("100")
        regla.onNodeWithText("PIN").performScrollTo().performTextInput("1234")
        regla.onNodeWithText("Guardar en frecuentes").performScrollTo().performClick()
        repeat(3) { avanzar() }
        regla.onNodeWithText("Nombre (opcional)").performScrollTo().performTextInput("Mamá")
        guardar("panel-transferir")
        regla.onNodeWithText("Transferir 100 CUP").performScrollTo().performClick()
        esperarTexto("Vas a transferir 100 CUP a 5*****23")
        regla.onNodeWithTag("deslizar-confirmar").assertContentDescriptionEquals("Transferir 100 CUP ahora")
        regla.onNodeWithTag("resumen-grande").assertTextEquals("100 CUP")
        regla.onNodeWithText("Se guardará en frecuentes como «Mamá».").assertExists()
        guardar("resumen-transferencia", regla.onNode(isDialog()))
        // Un toque no basta: hay que deslizar hasta el final.
        regla.onNodeWithTag("deslizar-confirmar").performTouchInput { click(centerLeft + androidx.compose.ui.geometry.Offset(20f, 0f)) }
        regla.onNodeWithTag("deslizar-confirmar").assertExists()
        regla.mainClock.autoAdvance = true
        regla.onNodeWithTag("deslizar-confirmar").performTouchInput { swipeRight(startX = left + 20f, endX = right, durationMillis = 400) }
        // Se abre la ventana de ETECSA (como las compras): allí se ve si se hizo.
        esperarTexto("Mira la ventana de ETECSA")
        // De verdad sale el código hacia el teléfono (llamada directa o, sin permiso, el marcador).
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val telecom = org.robolectric.Shadows.shadowOf(app.getSystemService(android.telecom.TelecomManager::class.java))
        val marcado = telecom.allOutgoingCalls.map { it.address.schemeSpecificPart } +
            listOfNotNull(org.robolectric.Shadows.shadowOf(app).nextStartedActivity?.data?.schemeSpecificPart)
        check(marcado.single() == "*234*1*51234523*1234*100#") { marcado.toString() }
        guardar("transferencia-hecha", regla.onNode(isDialog()))
        regla.onNodeWithText("Entendido").performClick()
        repeat(20) { avanzar() }
        // El PIN no queda en ningún sitio: ni en consultas ni en el registro (que solo lleva el número oculto).
        kotlinx.coroutines.runBlocking {
            check(base.consultas().todasRecargas().isEmpty())
            val compras = base.compras().lista()
            check(compras.single().nombre == "Transferencia a 5*****23") { compras.toString() }
            check(compras.none { "1234" in it.nombre || "1234" in it.productoId })
        }
        // Queda en frecuentes: la próxima vez, dos toques.
        check(regla.onAllNodesWithText("Mamá", substring = false).fetchSemanticsNodes().size == 2) // el campo y la ficha nueva
        guardar("frecuentes")
    }
}
