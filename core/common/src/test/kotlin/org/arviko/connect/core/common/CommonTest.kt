package org.arviko.connect.core.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NumeroCubacelTest {
    @Test
    fun `normaliza formatos habituales`() {
        listOf("51234567", "+53 5123 4567", "0053-51234567", "5351234567", "(5) 123-4567")
            .forEach { assertEquals("51234567", NumeroCubacel.normalizar(it), it) }
        assertEquals("61234567", NumeroCubacel.normalizar("61234567"))
    }

    @Test
    fun `rechaza numeros que no son moviles`() {
        listOf("7123456", "71234567", "5123456", "512345678", "5123abcd", "").forEach {
            assertNull(NumeroCubacel.normalizar(it), it)
        }
    }

    @Test
    fun `enmascara dejando primer digito y dos ultimos`() {
        assertEquals("5*****67", NumeroCubacel.enmascarar("51234567"))
    }
}

class RedactorTest {
    @Test
    fun `quita PIN y enmascara numeros`() {
        val texto = "Transferencia de 50.00 CUP al 51234567 realizada. PIN 9876."
        val r = Redactor.redactar(texto, listOf("9876"))
        assertFalse("9876" in r)
        assertFalse("51234567" in r)
        assertEquals("Transferencia de 50.00 CUP al 5*****67 realizada. PIN ••••.", r)
    }

    @Test
    fun `el secreto mas largo se quita primero`() {
        val r = Redactor.redactar("codigo 1234567890123456", listOf("1234", "1234567890123456"))
        assertEquals("codigo ••••", r)
    }

    @Test
    fun `numeros con prefijo 53 tambien se enmascaran`() {
        assertEquals("al 5*****67", Redactor.redactar("al +5351234567"))
    }
}

class PlantillaUssdTest {
    private val transferir = "*234*1*{numero}*{pin}*{importe}#"

    @Test
    fun `rellena una plantilla valida`() {
        val r = PlantillaUssd.rellenar(transferir, mapOf("numero" to "51234567", "pin" to "1234", "importe" to "50"))
        assertEquals("*234*1*51234567*1234*50#", r)
    }

    @Test
    fun `rechaza valores con asterisco o almohadilla`() {
        assertThrows<IllegalArgumentException> {
            PlantillaUssd.rellenar(transferir, mapOf("numero" to "51234567", "pin" to "1*2#", "importe" to "50"))
        }
    }

    @Test
    fun `el error no revela el PIN`() {
        val e = assertThrows<IllegalArgumentException> {
            PlantillaUssd.rellenar(transferir, mapOf("numero" to "51234567", "pin" to "12a4", "importe" to "50"))
        }
        assertFalse("12a4" in e.message.orEmpty())
    }

    @Test
    fun `rechaza valores que faltan o sobran`() {
        assertThrows<IllegalArgumentException> { PlantillaUssd.rellenar(transferir, mapOf("numero" to "51234567")) }
        assertThrows<IllegalArgumentException> {
            PlantillaUssd.rellenar("*222#", mapOf("pin" to "1234"))
        }
    }
}
