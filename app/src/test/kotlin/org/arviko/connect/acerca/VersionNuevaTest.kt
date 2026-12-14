package org.arviko.connect.acerca

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VersionNuevaTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val nueva = VersionPublicada(500, "0.6.0", "https://arviko-app.github.io/connect/", "", "a".repeat(64))
    private var preguntas = 0
    private val buscar: suspend () -> EstadoActualizacion = { preguntas++; EstadoActualizacion.Nueva(nueva) }

    @Before fun limpio() { VersionNueva.borrar(app); preguntas = 0; AvisoVersion.guardar(app, true, false) }

    @Test fun alAbrirPreguntaComoMuchoCadaTresHorasYSoloConInternet() = runBlocking {
        val t0 = 1_800_000_000_000L
        VersionNueva.alAbrir(app, t0, hayInternet = false, buscar = buscar)
        assertEquals(0, preguntas)
        VersionNueva.alAbrir(app, t0, hayInternet = true, buscar = buscar)
        VersionNueva.alAbrir(app, t0 + 3_600_000, hayInternet = true, buscar = buscar)
        assertEquals(1, preguntas)
        VersionNueva.alAbrir(app, t0 + 3 * 3_600_000L, hayInternet = true, buscar = buscar)
        assertEquals(2, preguntas)
    }

    @Test fun conElAvisoApagadoNoPregunta() = runBlocking {
        AvisoVersion.guardar(app, false, false)
        VersionNueva.alAbrir(app, 1L, hayInternet = true, buscar = buscar)
        assertEquals(0, preguntas)
    }

    @Test fun laTarjetaSaleHastaQueSeDescartaOSeInstala() = runBlocking {
        VersionNueva.alAbrir(app, 1L, hayInternet = true, buscar = buscar)
        assertEquals("0.6.0" to nueva.url, VersionNueva.pendiente(app, instalada = 99))
        assertNull(VersionNueva.pendiente(app, instalada = 500))
        VersionNueva.descartar(app)
        assertNull(VersionNueva.pendiente(app, instalada = 99))
        VersionNueva.guardar(app, nueva.copy(codigo = 501, nombre = "0.6.1"))
        assertEquals("0.6.1", VersionNueva.pendiente(app, instalada = 99)?.first)
    }

    @Test fun relojAtrasadoVuelveAMirar() {
        assertTrue(VersionNueva.tocaMirar(0, 5))
        assertTrue(VersionNueva.tocaMirar(10_000, 5))
        assertFalse(VersionNueva.tocaMirar(10_000, 20_000))
    }
}
