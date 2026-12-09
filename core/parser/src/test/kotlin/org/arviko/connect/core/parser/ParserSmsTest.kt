package org.arviko.connect.core.parser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Textos INVENTADOS con la forma habitual; se cambiarán por reales cuando los haya. */
class ParserSmsTest {
    @Test fun remitentes() {
        assertTrue(ParserSms.esDeEtecsa("Cubacel"))
        assertTrue(ParserSms.esDeEtecsa("ETECSA"))
        assertFalse(ParserSms.esDeEtecsa("+5351234567"))
        assertFalse(ParserSms.esDeEtecsa(null))
    }

    @Test fun recargaConImporte() {
        val s = ParserSms.leer("Usted ha recibido una recarga de 360,00 CUP. Gracias.")
        assertEquals(ParserSms.Tipo.RECARGA, s.tipo); assertEquals(36000L, s.importeCentimos)
    }

    @Test fun planConDatos() {
        val s = ParserSms.leer("Se ha activado el Plan de Datos 2 GB por 120 CUP.")
        assertEquals(ParserSms.Tipo.PLAN, s.tipo); assertEquals("2 GB", s.datos); assertEquals(12000L, s.importeCentimos)
    }

    @Test fun desconocidoNoFalla() {
        val s = ParserSms.leer("Hola")
        assertEquals(ParserSms.Tipo.OTRO, s.tipo); assertNull(s.importeCentimos); assertNull(s.datos)
    }
}
