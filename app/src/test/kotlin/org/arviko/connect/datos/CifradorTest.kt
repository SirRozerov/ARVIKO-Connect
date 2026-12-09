package org.arviko.connect.datos

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator

/** El cifrado de las contraseñas, con una clave en memoria (en el teléfono la da el almacén de claves). */
class CifradorTest {
    private val clave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val cifrador = CifradorAesGcm { clave }

    @Test fun vaYVuelve() {
        val s = cifrador.cifrar("Contraseña ñ 123".toCharArray(), "cuenta-1")
        assertArrayEquals("Contraseña ñ 123".toCharArray(), cifrador.descifrar(s, "cuenta-1"))
    }

    @Test fun ivDeDoceBytesYDistintoCadaVez() {
        val a = cifrador.cifrar("igual".toCharArray(), "c"); val b = cifrador.cifrar("igual".toCharArray(), "c")
        assertEquals(12, a.iv.size)
        assertFalse(a.iv.contentEquals(b.iv))
        assertFalse(a.datos.contentEquals(b.datos))
    }

    @Test fun noSePuedeUsarEnOtraCuenta() {
        val s = cifrador.cifrar("secreto".toCharArray(), "cuenta-1")
        assertThrows(AEADBadTagException::class.java) { cifrador.descifrar(s, "cuenta-2") }
    }

    @Test fun unCambioEnElCifradoSeDetecta() {
        val s = cifrador.cifrar("secreto".toCharArray(), "c")
        s.datos[0] = (s.datos[0] + 1).toByte()
        assertThrows(AEADBadTagException::class.java) { cifrador.descifrar(s, "c") }
    }

    @Test fun usuarioNauta() {
        assert(UsuarioNauta.valido("Pepe.Perez@nauta.com.cu"))
        assert(UsuarioNauta.valido(" ana@nauta.co.cu "))
        assert(UsuarioNauta.nacional("ana@nauta.co.cu"))
        // Nauta Plus y otros tipos se aceptan; solo se avisa si el dominio no es conocido.
        assert(UsuarioNauta.tipo("ana@nautaplus.com.cu") == "Nauta Plus")
        assert(UsuarioNauta.tipo("Ana@Nauta.com.cu") == "Nauta")
        assert(UsuarioNauta.tipo("ana@nauta.co.cu") == "Nauta nacional")
        assert(UsuarioNauta.valido("ana@gmail.com") && UsuarioNauta.tipo("ana@gmail.com") == null)
        assertFalse(UsuarioNauta.valido("ana"))
        assertFalse(UsuarioNauta.valido("ana@"))
    }
}

class ProximoPagoTest {
    private fun d(s: String) = java.time.LocalDate.parse(s)

    @Test fun esteMesSiAunNoHaPasado() = assertEquals(d("2026-12-15"), proximoPago(d("2026-12-09"), 15))
    @Test fun hoyMismo() = assertEquals(d("2026-12-09"), proximoPago(d("2026-12-09"), 9))
    @Test fun elMesQueViene() = assertEquals(d("2027-01-05"), proximoPago(d("2026-12-09"), 5))
    @Test fun mesesCortos() {
        assertEquals(d("2027-02-28"), proximoPago(d("2027-02-01"), 31))
        assertEquals(d("2026-04-30"), proximoPago(d("2026-04-01"), 31))
        assertEquals(d("2027-01-31"), proximoPago(d("2027-01-01"), 31))
    }
}
