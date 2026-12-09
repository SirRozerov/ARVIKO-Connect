package org.arviko.connect.ui

import org.arviko.connect.core.model.TipoConsulta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Mejora 3: la fecha de vencimiento sale de la respuesta de ETECSA y del día en que respondió. Texto ficticio. */
class VencimientoTest {
    @Test fun validosNDiasCuentaDesdeElDiaDeLaRespuesta() {
        val respuesta = "Datos: 1.91 GB validos 23 dias."
        val dia = LocalDate.of(2026, 11, 1)
        val ms = dia.atStartOfDay(ZoneId.systemDefault()).plusHours(10).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 11, 24), principalDe(TipoConsulta.DATOS, respuesta, ms)?.vence)
    }
}
