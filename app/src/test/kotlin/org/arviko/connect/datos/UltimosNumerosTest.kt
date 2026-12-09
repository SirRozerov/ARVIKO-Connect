package org.arviko.connect.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Números ficticios. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltimosNumerosTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun guardaCincoSinRepetirYSeBorra() {
        val t = UltimosNumeros.Tipo.COBRO_REVERTIDO
        (1..7).forEach { UltimosNumeros.anotar(app, t, "5123456$it") }
        UltimosNumeros.anotar(app, t, "51234565")
        assertEquals(listOf("51234565", "51234567", "51234566", "51234564", "51234563"), UltimosNumeros.lista(app, t))
        // Nada raro entra (ni PIN, ni códigos, ni números a medias).
        listOf("1234", "*99512345", "5123456#", "512345678").forEach { UltimosNumeros.anotar(app, t, it) }
        assertEquals(5, UltimosNumeros.lista(app, t).size)
        UltimosNumeros.quitar(app, t, "51234565")
        assertEquals("51234567", UltimosNumeros.lista(app, t).first())
        // Cada tipo va aparte.
        assertTrue(UltimosNumeros.lista(app, UltimosNumeros.Tipo.OCULTO).isEmpty())
    }

    @Test fun borrarTodoTambienLosBorra() {
        UltimosNumeros.anotar(app, UltimosNumeros.Tipo.TRANSFERENCIA, "51234567")
        java.util.concurrent.Executors.newSingleThreadExecutor().submit { CopiaSeguridad.borrarTodo(app) }.get()
        assertTrue(UltimosNumeros.lista(app, UltimosNumeros.Tipo.TRANSFERENCIA).isEmpty())
    }
}
