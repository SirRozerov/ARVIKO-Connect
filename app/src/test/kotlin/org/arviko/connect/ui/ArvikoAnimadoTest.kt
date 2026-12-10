package org.arviko.connect.ui

import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.decidirGamaBaja
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArvikoAnimadoTest {
    private fun saldo(cup: String) = "Saldo: $cup CUP. Datos: 1.91 GB. Linea activa hasta 23-10-27."

    @Test fun laCaraSigueAlUltimoSaldo() {
        assertEquals(EstadoMascota.DORMIDO, caraSaldo(null))
        assertEquals(EstadoMascota.TRISTE, caraSaldo(saldo("8.96")))
        assertEquals(EstadoMascota.TRISTE, caraSaldo(saldo("99.99")))
        assertEquals(EstadoMascota.ALEGRE, caraSaldo(saldo("100.00")))
        assertEquals(EstadoMascota.ALEGRE, caraSaldo(saldo("500.00")))
        assertEquals(EstadoMascota.SORPRENDIDO, caraSaldo(saldo("500.01")))
        assertEquals(EstadoMascota.SORPRENDIDO, caraSaldo(saldo("1250.00")))
    }

    @Test fun detectaElTelefonoModesto() {
        val gb = 1_000_000_000L
        assertTrue(decidirGamaBaja(ramBaja = true, memoryClassMb = 512, ramTotal = 8 * gb, hz = 120f))
        assertTrue(decidirGamaBaja(false, 128, 3 * gb, 60f))
        assertTrue(decidirGamaBaja(false, 256, 2 * gb, 60f))
        assertTrue(decidirGamaBaja(false, 256, 4 * gb, 50f))
        assertFalse(decidirGamaBaja(false, 256, 4 * gb, 60f))
        assertFalse("sin datos de Android no se castiga", decidirGamaBaja(false, 0, 0, 0f))
    }

    @Test fun elConfetiEsSiempreIgualParaElMismoDisparo() {
        assertEquals(piezasConfeti(semilla = 3), piezasConfeti(semilla = 3))
        assertTrue(piezasConfeti().all { it.x in 0f..1f && it.retraso in 0f..0.25f })
    }
}
