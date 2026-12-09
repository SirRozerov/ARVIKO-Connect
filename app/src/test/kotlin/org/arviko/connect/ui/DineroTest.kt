package org.arviko.connect.ui

import org.arviko.connect.telefonia.RegistroTecnico
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Auditoría 9 dic: todo lo que toca dinero. Números y claves ficticios. */
class DineroTest {
    private val pin = "4821"

    @Test fun tablaDeCodigos() {
        assertEquals("*234*1*51234567*4821*25#", codigoTransferencia("51234567", pin.toCharArray(), 25))
        assertEquals("*234*1*61234567*4821*100000#", codigoTransferencia("61234567", pin.toCharArray(), 100_000))
        assertEquals("*234*2*4821*90731#", codigoCambioClave(pin.toCharArray(), "90731".toCharArray()))
        assertEquals("*662*1234567890123456#", codigoRecarga("1234567890123456".toCharArray()))
    }

    @Test fun numeroCubacelLimpio() {
        listOf("51234567", "+53 5123 4567", "+5351234567", "0053 51234567", "5123-4567", " 5 123 45 67 ", "53 5123-4567")
            .forEach { assertEquals(it, "51234567", numeroCubacel(it)) }
        assertEquals("61234567", numeroCubacel("+53 6123 4567"))
        // Fijos, cortos, largos o que no empiezan por 5/6: no.
        listOf("71234567", "41234567", "5123456", "512345678", "", "+53", "53 7123 4567", "abcdefgh")
            .forEach { assertNull(it, numeroCubacel(it)) }
    }

    @Test fun montoYCodigoSoloConCifrasValidas() {
        listOf(0L, -5L, 100_001L, Long.MAX_VALUE).forEach { assertNull(codigoTransferencia("51234567", pin.toCharArray(), it)) }
        // El número entra tal cual al código: nada de * o # metidos.
        listOf("5123456*", "5123#567", "+5351234567", "51234567 ").forEach { assertNull(codigoTransferencia(it, pin.toCharArray(), 25)) }
        listOf("", "123", "123456789", "12a4", "12*4", "12#4").forEach { assertNull(codigoTransferencia("51234567", it.toCharArray(), 25)) }
        listOf("", "123456789", "12345678901234567890123", "12345678*0", "1234567890#").forEach { assertNull(codigoRecarga(it.toCharArray())) }
    }

    @Test fun elPinNoApareceEnLoQueSeGuardaOEnsena() {
        val codigo = codigoTransferencia("51234567", pin.toCharArray(), 25)!!
        // Registro técnico: tapa número, PIN y monto.
        val tapado = RegistroTecnico.tapar(codigo)
        assertFalse(tapado, pin in tapado); assertFalse(tapado, "51234567" in tapado)
        val recarga = RegistroTecnico.tapar(codigoRecarga("9876543210987654".toCharArray())!!)
        assertFalse(recarga, "9876543210987654" in recarga)
        assertFalse(RegistroTecnico.tapar(codigoCambioClave(pin.toCharArray(), "90731".toCharArray())!!).let { pin in it || "90731" in it })
        // Lo que se enseña tras transferir no lleva el PIN.
        val r = interpretarTransferencia("Usted ha transferido 25 CUP al numero 51234567.", 25, numeroOculto("51234567"))
        assertFalse(r.toString(), pin in r.toString())
        assertEquals("5*****67", numeroOculto("51234567"))
    }

    @Test fun nadaRaroSeInterpretaComoExito() {
        // Solo el SMS de ETECSA de éxito cuenta como hecho; cualquier otra cosa no.
        listOf("", "Error Temporal", "Opcion no valida", "Su solicitud esta siendo procesada", "Clave incorrecta", "Transferencia de saldo fallida")
            .forEach { assertFalse(it, interpretarTransferencia(it, 25, "x").exito) }
        listOf("", "Error Temporal", "Codigo invalido", "Opcion no valida").forEach { assertFalse(it, interpretarRecarga(it).exito) }
    }

    @Test fun adelantaSaldo() {
        // Comprobado por Roz: *234*3*1# abre la pregunta de ETECSA. La cantidad la escribe la persona.
        assertEquals("*234*3*1#", codigoAdelanto(25)); assertEquals("*234*3*1#", codigoAdelanto(50))
        assertFalse(ADELANTO_ENCADENADO)
        listOf(0, 10, 30, 100, -25).forEach { assertNull(codigoAdelanto(it)) }
        assertEquals("*234*3*1*50#", codigoAdelanto(50, encadenado = true))
    }
}
