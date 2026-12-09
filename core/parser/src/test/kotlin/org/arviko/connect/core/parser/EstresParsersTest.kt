package org.arviko.connect.core.parser

import org.arviko.connect.core.model.ResultadoParseo
import org.arviko.connect.core.model.TipoConsulta
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.random.Random

/** Respuestas rotas o enormes: ningún lector puede lanzar; lo que no entienda queda sin interpretar. */
class EstresParsersTest {
    private val hoy = LocalDate.of(2026, 12, 9)

    private fun todos(texto: String) {
        TipoConsulta.entries.forEach { ParserUssd.parsear(it, texto, hoy) }
        MenuUssd.leer(texto)
        MenuUssd.precioCentimos(texto)
        ParserRecarga.parsear(texto, hoy)
        ParserSms.leer(texto)
    }

    @Test fun cifrasEnormesNoRompenNada() {
        val grande = "9".repeat(40)
        listOf(
            "Saldo: $grande CUP", "Saldo: $grande,99 CUP vence 31-12-2026", "Datos: $grande GB", "Datos: $grande MB",
            "Voz: $grande:59:59", "Voz: $grande min", "SMS: $grande", "$grande SMS", "Bono $grande dias",
            "Marque $grande para confirmar", "4GB x $grande.00", "1 - Datos\n$grande - Voz",
            "Usted puede recargar a partir del 99-99-9999", "31-02-2026", "0-0-0", "Ha transferido $grande CUP",
            "Usted ha recibido $grande,$grande CUP", "Saldo: 1e400 CUP", "Saldo: ,,, CUP", "Saldo: NaN CUP",
            "valido por $grande dias", "",
        ).forEach(::todos)
        assertInstanceOf(ResultadoParseo.NoInterpretado::class.java, ParserUssd.parsear(TipoConsulta.SMS, "SMS: $grande", hoy))
        assertEquals(null, MenuUssd.precioCentimos("4GB x $grande.00"))
    }

    @Test fun textoAlAzarNoRompeNada() {
        val r = Random(20261209)
        val piezas = listOf("Saldo", "CUP", "GB", "MB", "KB", "SMS", "min", "Bono", "vence", "dias", "Marque", "para confirmar",
            ":", "-", "/", ",", ".", " ", "\n", "x", "de diciembre", "del", "ha transferido", "recargar", "9999999999999999999999")
        repeat(5_000) {
            val t = buildString {
                repeat(r.nextInt(1, 25)) {
                    if (r.nextBoolean()) append(piezas.random(r)) else append(r.nextLong(0, Long.MAX_VALUE).toString().take(r.nextInt(1, 20)))
                    if (r.nextInt(5) == 0) append(r.nextInt(0x20, 0x2FF).toChar())
                }
            }
            todos(t)
        }
    }
}
