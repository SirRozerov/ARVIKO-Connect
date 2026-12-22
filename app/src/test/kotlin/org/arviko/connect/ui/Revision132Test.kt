package org.arviko.connect.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.R
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.ModoTema
import org.arviko.connect.core.designsystem.TamanoLetra
import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.Bloqueo
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.TipoCuenta
import org.arviko.connect.red.Ventanita
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.widget.WidgetSaldo
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.text.Normalizer
import java.time.LocalDate
import java.time.ZoneId

/** Capturas de revisión de la 1.3.2 (datos INVENTADOS) en claro, oscuro y negro puro, a 360×640 y 412×915. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w360dp-h640dp-xhdpi")
class Revision132Test {
    @get:Rule val regla = createComposeRule()

    private class Combo(val tema: String, val letra: String, val apariencia: AjustesApariencia)

    private val app get() = RuntimeEnvironment.getApplication()
    private val ancho get() = app.resources.configuration.screenWidthDp
    private val tamano get() = "${ancho}x${app.resources.configuration.screenHeightDp}"
    private val carpeta = File(System.getProperty("capturas.dir"), "1.3.2/revision").apply { mkdirs() }

    @After fun limpiar() {
        RepositorioConsultas.ponerParaPruebas(null)
        Bloqueo.reiniciar()
    }

    private fun combos(): List<Combo> {
        val temas = listOf("claro" to AjustesApariencia(modo = ModoTema.CLARO, reducirAnimaciones = true),
            "oscuro" to AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true),
            "negro" to AjustesApariencia(modo = ModoTema.OSCURO, reducirAnimaciones = true, negroPuro = true))
        val letras = if (ancho == 360) listOf("normal" to TamanoLetra.NORMAL, "muygrande" to TamanoLetra.MUY_GRANDE)
            else listOf("normal" to TamanoLetra.NORMAL)
        return letras.flatMap { (l, t) -> temas.map { (n, a) -> Combo(n, l, a.copy(tamanoLetra = t)) } }
    }

    private fun png(nombre: String, b: Bitmap) = File(carpeta, "$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun guardar(pantalla: String, c: Combo, nodo: SemanticsNodeInteraction? = null) {
        regla.waitForIdle()
        val foto = (nodo ?: regla.onRoot()).captureToImage().asAndroidBitmap()
        png("$pantalla-${c.tema}-$tamano-${c.letra}", foto)
    }

    private fun recorrer(combos: List<Combo> = combos(), contenido: @Composable (AjustesApariencia) -> Unit, pasos: (Combo) -> Unit) {
        var actual by mutableStateOf(combos.first().apariencia)
        regla.setContent { key(actual) { contenido(actual) } }
        combos.forEach { c ->
            regla.runOnIdle { actual = c.apariencia }
            regla.waitForIdle()
            pasos(c)
        }
    }

    private fun app(pestana: Pestana, pasos: (Combo) -> Unit) =
        recorrer(contenido = { a -> ConnectApp(pestana, a) }, pasos = pasos)

    private fun slug(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        .lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun bajar() = regla.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f) }

    private fun conDatos(): BaseConnect {
        val base = Room.inMemoryDatabaseBuilder(app, BaseConnect::class.java).allowMainThreadQueries().build()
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

    private fun esperarDatos() = regla.waitUntil(5_000) { regla.onAllNodesWithText("1,38 GB").fetchSemanticsNodes().isNotEmpty() }

    private fun inicio() {
        conDatos()
        app(Pestana.INICIO) { c ->
            esperarDatos()
            guardar("inicio-arriba", c)
            regla.onNodeWithText("Próximos días").performScrollTo()
            repeat(6) { bajar() }
            guardar("inicio-abajo", c)
        }
    }

    private fun tuLinea() {
        conDatos()
        app(Pestana.INICIO) { c ->
            esperarDatos()
            regla.onNodeWithTag("saldo").performClick()
            regla.waitForIdle()
            guardar("tu-linea-detalle", c)
            regla.onNodeWithContentDescription("Volver").performClick()
        }
    }

    private fun comprar() = app(Pestana.COMPRAR) { c ->
        guardar("comprar-arriba", c)
        regla.onNodeWithText("Combinado 2 GB").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        guardar("comprar-elegido", c)
        regla.onNodeWithContentDescription("Comprar Combinado 2 GB por 120 CUP").performSemanticsAction(SemanticsActions.OnClick)
        regla.waitForIdle()
        regla.onNodeWithText("¿Comprar Combinado 2 GB", substring = true).assertExists()
        guardar("comprar-dialogo", c, regla.onNode(isDialog()))
        regla.onNodeWithText("Cancelar").performClick()
        regla.waitForIdle()
        repeat(8) { bajar() }
        guardar("comprar-abajo", c)
    }

    private fun nautaVacio() = app(Pestana.NAUTA) { c ->
        guardar("nauta-vacio", c)
    }

    private fun nautaConCuentas() {
        runBlocking {
            val dao = BaseConnect.de(app).cuentas()
            dao.guardar(CuentaNauta("a", "prueba1@nauta.com.cu", "Casa", TipoCuenta.WIFI, ByteArray(12), ByteArray(16)))
            dao.guardar(CuentaNauta("b", "prueba2@nauta.com.cu", "Trabajo", TipoCuenta.WIFI, null, null))
        }
        app(Pestana.NAUTA) { c ->
            regla.waitUntil(5_000) { regla.onAllNodesWithText("Casa").fetchSemanticsNodes().isNotEmpty() }
            guardar("nauta-cuentas", c)
            bajar()
            guardar("nauta-cuentas-abajo", c)
        }
    }

    private val seccionesAjustes = listOf("Tu línea", "Historial", "Apariencia", "Seguridad y privacidad", "Alertas y permisos", "Conexión",
        "Tus datos", "Ayuda", "Logros", "Información y códigos", "Acerca de")

    private fun ajustes() {
        conDatos()
        app(Pestana.MAS) { c ->
            guardar("ajustes-cerrado", c)
            seccionesAjustes.forEach { s ->
                regla.onAllNodesWithText(s)[0].performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
                guardar("ajustes-${slug(s)}", c)
                bajar()
                guardar("ajustes-${slug(s)}-2", c)
                regla.onNodeWithContentDescription("Volver").performClick()
                regla.waitForIdle()
            }
        }
    }

    private fun menu() {
        conDatos()
        app(Pestana.INICIO) { c ->
            regla.onNodeWithContentDescription("Abrir menú").performClick()
            guardar("menu-lateral", c)
            SeccionMenu.entries.forEach { s ->
                regla.onNode(androidx.compose.ui.test.hasText(s.titulo) and androidx.compose.ui.test.isSelectable()).performClick()
                regla.waitForIdle()
                guardar("menu-${slug(s.titulo)}", c)
                regla.onNodeWithContentDescription("Volver").performClick()
                regla.waitForIdle()
                regla.onNodeWithContentDescription("Abrir menú").performClick()
            }
        }
    }

    private fun permisos() = recorrer(contenido = { a -> ConnectApp(aparienciaInicial = a, primerArranque = true) }) { c ->
        regla.onNodeWithText("Paso 1 de 3").assertExists()
        guardar("permisos-bienvenida", c)
        regla.onNodeWithText("Empezar").performScrollTo().performClick()
        regla.onNodeWithText("Permisos de ARVIKO Connect").assertExists()
        guardar("permisos-lista", c)
        regla.onNodeWithText("Ahora no").performScrollTo().performClick()
        regla.onNodeWithText("¡Todo listo!").assertExists()
        guardar("permisos-listo", c)
    }

    private fun bloqueo() {
        val b = Bloqueo.de(app)
        b.ponerPin("4821".toCharArray())
        b.alSalir(1_000); b.alVolver(1_000 + 61_000)
        recorrer(contenido = { a -> ConnectApp(Pestana.INICIO, a, bloqueo = b) }) { c ->
            regla.onNodeWithText("ARVIKO está bloqueada").assertExists()
            guardar("bloqueo-pin", c)
        }
        b.quitarPin()
    }

    private fun pedirSaldo() {
        NumeroPropio.guardar(app, "51234567")
        recorrer(contenido = { a ->
            ConnectTheme(a) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { HojaPedirSaldo() }
                }
            }
        }) { c -> guardar("pedir-saldo", c) }
    }

    private fun inicioSistema() {
        conDatos()
        val a = AjustesApariencia(modo = ModoTema.SISTEMA, reducirAnimaciones = true)
        recorrer(listOf(Combo("sistema-noche", "normal", a)), { ap -> ConnectApp(Pestana.INICIO, ap) }) { c ->
            esperarDatos()
            guardar("inicio-arriba", c)
        }
    }

    @Test fun inicio360() = inicio()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun inicio412() = inicio()
    @Test @Config(qualifiers = "+night") fun inicioSistema360() = inicioSistema()
    @Test @Config(qualifiers = "w412dp-h915dp-night-xhdpi") fun inicioSistema412() = inicioSistema()

    @Test fun tuLinea360() = tuLinea()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun tuLinea412() = tuLinea()

    @Test fun comprar360() = comprar()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun comprar412() = comprar()

    @Test fun nautaVacio360() = nautaVacio()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun nautaVacio412() = nautaVacio()

    @Test fun nautaCuentas360() = nautaConCuentas()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun nautaCuentas412() = nautaConCuentas()

    @Test fun ajustes360() = ajustes()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun ajustes412() = ajustes()

    @Test fun menu360() = menu()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun menu412() = menu()

    @Test fun permisos360() = permisos()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun permisos412() = permisos()

    @Test fun bloqueo360() = bloqueo()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun bloqueo412() = bloqueo()

    @Test fun pedirSaldo360() = pedirSaldo()
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun pedirSaldo412() = pedirSaldo()

    private fun vistaABitmap(v: View, anchoDp: Int, altoDp: Int): Bitmap {
        val d = app.resources.displayMetrics.density
        val an = (anchoDp * d).toInt(); val al = (altoDp * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(an, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(al, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, an, al)
        return Bitmap.createBitmap(an, al, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).apply { drawColor(0xFF3A3F5C.toInt()); v.draw(this) } }
    }

    @Test fun widgets() {
        val d = WidgetSaldo.datos("Saldo: 250.00 CUP.", "Bono: 120.00 CUP vence 20-12-26.",
            EstadoRecarga.Bloqueada(LocalDate.of(2026, 12, 27), estimado = false),
            LocalDate.of(2026, 12, 9).atTime(10, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        val grande = RemoteViews(app.packageName, R.layout.widget_saldo).apply {
            setTextViewText(R.id.widget_saldo, d.saldo); setTextViewText(R.id.widget_bono, d.bono)
            setTextViewText(R.id.widget_recarga, d.recarga); setTextViewText(R.id.widget_actualizado, d.actualizado)
        }
        png("widget-saldo", vistaABitmap(grande.apply(app, FrameLayout(app)), 320, 140))
        val mini = RemoteViews(app.packageName, R.layout.widget_mini).apply {
            setTextViewText(R.id.mini_saldo, "250 CUP"); setTextViewText(R.id.mini_linea, "Datos: 1,9 GB · vence 24 dic")
        }
        png("widget-mini", vistaABitmap(mini.apply(app, FrameLayout(app)), 160, 64))
        listOf(EstadoMascota.TRISTE to "45,50 CUP", EstadoMascota.ALEGRE to "250,00 CUP").forEach { (e, saldo) ->
            val v = WidgetSaldo.vistaArviko(app, e, WidgetSaldo.caraWidget(e, Traje.NORMAL), saldo, "Consultado el 10 dic, 09:41")
            png("widget-arviko-${e.name.lowercase()}", vistaABitmap(v.apply(app, FrameLayout(app)), 170, 170))
        }
    }

    @Test fun ventanita() {
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        val v = Ventanita(app) {}
        check(v.mostrar()) { "la ventanita no se pudo mostrar" }
        v.poner(1_250_000, 84_000)
        val campo = Ventanita::class.java.getDeclaredField("vista").apply { isAccessible = true }
        val vista = campo.get(v) as View
        vista.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        vista.layout(0, 0, vista.measuredWidth, vista.measuredHeight)
        val b = Bitmap.createBitmap(vista.measuredWidth, vista.measuredHeight, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(0xFF3A3F5C.toInt()); vista.draw(this) }
        png("ventanita", b)
        v.quitar()
    }
}
