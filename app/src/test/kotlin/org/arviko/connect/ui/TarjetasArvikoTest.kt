package org.arviko.connect.ui

import android.graphics.Bitmap
import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.datos.Logro
import org.arviko.connect.datos.Logros
import org.arviko.connect.datos.Trajes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.YearMonth

/** Tarjetas para compartir (datos INVENTADOS). Las imágenes quedan en capturas/ para revisarlas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class TarjetasArvikoTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
    private fun png(nombre: String, b: Bitmap) = File(dir, "$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun nuncaLaMismaCaraDosVecesSeguidas() {
        app.getSharedPreferences("expresiones", 0).edit().clear().commit()
        var anterior = Expresiones.siguiente(app, "pedir", Expresiones.PEDIR)
        repeat(50) {
            val nueva = Expresiones.siguiente(app, "pedir", Expresiones.PEDIR)
            assertNotEquals(anterior, nueva)
            anterior = nueva
        }
        assertEquals(Expresiones.PEDIR[0], Expresiones.elegir(listOf(Expresiones.PEDIR[0]), Expresiones.PEDIR[0]))
    }

    @Test fun cadaCaraSeVeDistinta() {
        (Expresiones.PEDIR + Expresiones.ALEGRIA).distinct().map { e ->
            val b = tarjetaPedirSaldo("51234567", Traje.NORMAL, e)
            IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }.contentHashCode()
        }.let { assertEquals(it.size, it.toSet().size) }
    }

    @Test fun tarjetasSinDatosPrivados() {
        val e = Expresiones.ALEGRIA[0]
        png("tarjeta-pedir-1", tarjetaPedirSaldo("51234567", Traje.NORMAL, Expresiones.PEDIR[3]))
        png("tarjeta-pedir-2", tarjetaPedirSaldo("51234567", Traje.GORRA, Expresiones.PEDIR[5]))
        png("tarjeta-gracias", imagenTarjeta(Tarjeta.GRACIAS, Traje.BUFANDA, e))
        png("tarjeta-regalo", imagenTarjeta(Tarjeta.REGALO, Traje.NORMAL, Expresiones.ALEGRIA[2], 50_00))
        png("tarjeta-cumple", imagenTarjeta(Tarjeta.CUMPLE, Traje.NORMAL, Expresiones.ALEGRIA[1], 100_00))
        png("tarjeta-comprobante", imagenComprobante(Comprobante(120_00, "5*****67", 1_765_460_000_000L), Traje.AURICULARES,
            expresion = Expresiones.ALEGRIA[5]))
        val mes = ResumenMes(YearMonth.of(2026, 11), consultas = 34, compras = 3, gastoCentimos = 75_00, minutosNauta = 185)
        png("tarjeta-tu-mes", imagenTuMes(mes, Traje.GORRO_FIESTA, Expresiones.ALEGRIA[3]))
        assertFalse(lineasResumen(mes, oculto = true).any { "CUP" in it })
    }

    @Test fun logrosDeUsoNoDeGasto() {
        app.getSharedPreferences(Logros.ARCHIVO, 0).edit().clear().commit()
        repeat(Logros.CONSULTAS_CURIOSO - 1) { Logros.contarConsulta(app) }
        assertNull(Logros.cuando(app, Logro.CURIOSO))
        Logros.contarConsulta(app)
        assertTrue(Logros.cuando(app, Logro.CURIOSO) != null)
        assertEquals(Logro.MENSAJERO, Trajes.logroDe(Traje.GORRO_FIESTA))
        assertEquals(Logro.CURIOSO, Trajes.logroDe(Traje.AURICULARES))
        assertEquals(Logro.PRECAVIDO, Trajes.logroDe(Traje.BUFANDA))
        assertTrue(Trajes.desbloqueado(Traje.AURICULARES, Logros.conseguidos(app).keys))
    }

    @Test fun limpiaLasImagenesViejas() {
        val carpeta = File(app.cacheDir, "compartir").apply { mkdirs() }
        val vieja = File(carpeta, "vieja.png").apply { writeText("x"); setLastModified(1_000L) }
        val nueva = File(carpeta, "nueva.png").apply { writeText("x") }
        limpiarCompartidos(app)
        assertFalse(vieja.exists()); assertTrue(nueva.exists())
    }
}
