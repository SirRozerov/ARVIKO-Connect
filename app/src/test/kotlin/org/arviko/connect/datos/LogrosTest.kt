package org.arviko.connect.datos

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LogrosTest {
    private val c: Context = RuntimeEnvironment.getApplication()
    private val dia = 24 * 3600_000L

    @Test fun sinNadaGuardadoNoHayLogros() = assertTrue(Logros.conseguidos(c).isEmpty())

    @Test fun unLogroSeConsigueUnaSolaVez() {
        assertTrue(Logros.conseguir(c, Logro.PRIMERA_COMPRA, 1000L, avisar = false))
        assertFalse(Logros.conseguir(c, Logro.PRIMERA_COMPRA, 2000L, avisar = false))
        assertEquals(1000L, Logros.cuando(c, Logro.PRIMERA_COMPRA))
    }

    @Test fun laSemanaCuentaDesdeElPrimerDia() {
        val inicio = 1_700_000_000_000L
        Logros.alAbrir(c, inicio)
        Logros.alAbrir(c, inicio + 6 * dia)
        assertNull(Logros.cuando(c, Logro.UNA_SEMANA))
        Logros.alAbrir(c, inicio + 7 * dia)
        assertEquals(inicio + 7 * dia, Logros.cuando(c, Logro.UNA_SEMANA))
    }

    @Test fun borrarTodoTambienBorraLosLogros() {
        Logros.conseguir(c, Logro.PRIMERA_NAUTA, avisar = false)
        java.util.concurrent.Executors.newSingleThreadExecutor().submit { CopiaSeguridad.borrarTodo(c) }.get()
        assertTrue(Logros.conseguidos(c).isEmpty())
    }
}
