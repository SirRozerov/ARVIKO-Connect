package org.arviko.connect.datos

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Datos y contraseñas INVENTADOS para la prueba. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CopiaCifradaTest {
    private val texto = "{\"app\":\"ARVIKO Connect\",\"secreto\":\"inventado\"}".toByteArray()
    private val rapido = 10_000

    private inline fun <reified E : Throwable> lanza(bloque: () -> Unit) {
        try { bloque(); fail("Debía lanzar ${E::class.simpleName}") } catch (e: Throwable) { if (e !is E) throw e }
    }

    @Test fun idaYVuelta() {
        val sellado = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido)
        assertTrue(CopiaCifrada.esCifrada(sellado))
        assertFalse(String(sellado, Charsets.ISO_8859_1).contains("inventado"))
        assertArrayEquals(texto, CopiaCifrada.descifrar(sellado, "clave-larga-1".toCharArray()))
    }

    @Test fun porDefectoUsaAlMenos210000Iteraciones() {
        val sellado = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray())
        val iter = java.nio.ByteBuffer.wrap(sellado, 6, 4).int
        assertTrue(iter >= 210_000)
        assertArrayEquals(texto, CopiaCifrada.descifrar(sellado, "clave-larga-1".toCharArray()))
    }

    @Test fun cadaCopiaTieneSalYNonceDistintos() {
        val a = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido)
        val b = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido)
        assertFalse(a.copyOfRange(10, 38).contentEquals(b.copyOfRange(10, 38)))
    }

    @Test fun contrasenaMala() {
        val sellado = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido)
        lanza<CopiaCifrada.Error.ContrasenaMala> { CopiaCifrada.descifrar(sellado, "clave-larga-2".toCharArray()) }
    }

    @Test fun archivoAlterado() {
        val sellado = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido)
        val datos = sellado.copyOf().also { it[it.size - 3] = (it[it.size - 3] + 1).toByte() }
        lanza<CopiaCifrada.Error.ContrasenaMala> { CopiaCifrada.descifrar(datos, "clave-larga-1".toCharArray()) }
        val cabecera = sellado.copyOf().also { it[15] = (it[15] + 1).toByte() }
        lanza<CopiaCifrada.Error.ContrasenaMala> { CopiaCifrada.descifrar(cabecera, "clave-larga-1".toCharArray()) }
    }

    @Test fun versionDesconocida() {
        val sellado = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido).also { it[5] = 9 }
        lanza<CopiaCifrada.Error.VersionNueva> { CopiaCifrada.descifrar(sellado, "clave-larga-1".toCharArray()) }
    }

    @Test fun noEsCopia() {
        lanza<CopiaCifrada.Error.NoEsCopia> { CopiaCifrada.descifrar("{\"app\":1}".toByteArray(), "x".toCharArray()) }
        val enorme = CopiaCifrada.cifrar(texto, "clave-larga-1".toCharArray(), rapido).also { java.nio.ByteBuffer.wrap(it).putInt(6, Int.MAX_VALUE) }
        lanza<CopiaCifrada.Error.NoEsCopia> { CopiaCifrada.descifrar(enorme, "clave-larga-1".toCharArray()) }
    }

    @Test fun lasClavesSoloVanEnLaCopiaCifrada() {
        val copia = Copia(cuentas = listOf(CuentaSinClave("prueba@nauta.com.cu", "Mía", TipoCuenta.WIFI, "inventada123")))
        assertFalse(CopiaSeguridad.aJson(copia, 0).contains("inventada123"))
        val conClaves = CopiaSeguridad.aJson(copia, 0, conClaves = true)
        assertEquals("inventada123", CopiaSeguridad.deJson(conClaves).cuentas.single().clave)
        assertNull(CopiaSeguridad.deJson(CopiaSeguridad.aJson(copia, 0)).cuentas.single().clave)
        assertFalse(copia.cuentas.single().toString().contains("inventada"))
    }

    @Test fun contrasenaDeLaCopia() {
        assertEquals("Usa al menos 8 caracteres.", org.arviko.connect.ui.problemaContrasena("corta", "corta"))
        assertEquals("Las dos contraseñas no coinciden.", org.arviko.connect.ui.problemaContrasena("clave-larga", "clave-larg"))
        assertNull(org.arviko.connect.ui.problemaContrasena("clave-larga", "clave-larga"))
    }
}
