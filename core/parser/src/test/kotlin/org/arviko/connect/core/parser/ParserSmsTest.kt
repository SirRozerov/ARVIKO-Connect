package org.arviko.connect.core.parser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Textos copiados de SMS reales de ETECSA (capturas del 9 dic 2026). Los números de teléfono se
 * cambiaron por uno FICTICIO (51234567); no hay nombres ni números reales.
 */
class ParserSmsTest {
    private fun l(s: String) = ParserSms.leer(s)

    @Test fun remitentes() {
        assertTrue(ParserSms.esDeEtecsa("Cubacel"))
        assertTrue(ParserSms.esDeEtecsa("ETECSA"))
        assertFalse(ParserSms.esDeEtecsa("+5351234567"))
        assertFalse(ParserSms.esDeEtecsa(null))
    }

    @Test fun transferenciaEnviada() {
        val s = l("Usted ha transferido 120 CUP al numero 51234567. Saldo principal 110.6 CUP, linea activa hasta 2027-10-23, vence 2028-04-20")
        assertEquals(ParserSms.Tipo.TRANSFERENCIA_ENVIADA, s.tipo)
        assertEquals(12000L, s.importeCentimos); assertEquals(11060L, s.saldoCentimos); assertNull(s.fecha)
    }

    @Test fun transferenciaRecibidaSinEspacio() {
        val s = l("Usted ha recibido 30.0 CUP del numero 51234567.Saldo principal 128.96 CUP, linea activa hasta 2027-10-23, vence 2028-04-20")
        assertEquals(ParserSms.Tipo.TRANSFERENCIA_RECIBIDA, s.tipo)
        assertEquals(3000L, s.importeCentimos); assertEquals(12896L, s.saldoCentimos)
    }

    @Test fun transferenciaFallida() {
        val s = l("Transferencia de saldo fallida. Ud tiene solo 114.6 CUP.")
        assertEquals(ParserSms.Tipo.TRANSFERENCIA_FALLIDA, s.tipo)
        assertNull(s.importeCentimos); assertEquals(11460L, s.saldoCentimos)
    }

    @Test fun compraDePlan() {
        val s = l("ETECSA Plan Nacional: Se ha comprado Plan 6GB+60MIN+70SMS valido por 35 dias, se activa con el primer uso. Se desconto 360.00 CUP. Saldo actual 8.96 CUP")
        assertEquals(ParserSms.Tipo.COMPRA, s.tipo)
        assertEquals("Plan 6GB+60MIN+70SMS", s.plan); assertEquals(36000L, s.importeCentimos); assertEquals(896L, s.saldoCentimos)
        val p = l("ETECSA Plan Nacional: Se ha comprado Plan 2GB+15MIN+20SMS valido por 35 dias, se activa con el primer uso. Se desconto 120.00 CUP. Saldo actual 240.6 CUP")
        assertEquals("Plan 2GB+15MIN+20SMS", p.plan); assertEquals(12000L, p.importeCentimos)
    }

    @Test fun topeDeRecargaYDuplicados() {
        val txt = "Usted alcanzo el monto de recarga permitido en 30 dias (360 CUP), puede recargar posterior al dia 27-12-26"
        val s = l(txt)
        assertEquals(ParserSms.Tipo.TOPE_RECARGA, s.tipo)
        assertEquals(LocalDate.of(2026, 12, 27), s.fecha); assertEquals(36000L, s.importeCentimos)
        assertEquals(1, ParserSms.sinRepetidos(listOf(txt, "$txt ", txt.uppercase())) { it }.size)
    }

    @Test fun alertas() {
        val a = l("ALERTA. Su plan de Datos vence el 13-11-26. Compre un nuevo plan.")
        assertEquals(ParserSms.Tipo.AVISO, a.tipo); assertEquals(LocalDate.of(2026, 11, 13), a.fecha)
        assertEquals(ParserSms.Tipo.AVISO, l("ALERTA. Ha consumido la mayoria de su plan de Datos.").tipo)
        val b = l("Su bonificacion de datos vence el 12-11-2026.")
        assertEquals(ParserSms.Tipo.AVISO, b.tipo); assertEquals(LocalDate.of(2026, 11, 12), b.fecha)
    }

    @Test fun conTildesYMayusculas() {
        val s = l("USTED HA TRANSFERIDO 50,5 CUP al número 51234567. Saldo Principal: 10 CUP")
        assertEquals(ParserSms.Tipo.TRANSFERENCIA_ENVIADA, s.tipo); assertEquals(5050L, s.importeCentimos); assertEquals(1000L, s.saldoCentimos)
    }

    @Test fun promocionesSeIgnoran() {
        assertFalse(l("ETECSA Promocion: recargue y reciba un bono").mostrar)
        assertFalse(l("Promo Internacional: bono de datos al recargar desde el exterior").mostrar)
    }

    @Test fun desconocidoNoFalla() {
        val s = l("Hola")
        assertEquals(ParserSms.Tipo.OTRO, s.tipo); assertNull(s.importeCentimos); assertNull(s.saldoCentimos)
    }
}
