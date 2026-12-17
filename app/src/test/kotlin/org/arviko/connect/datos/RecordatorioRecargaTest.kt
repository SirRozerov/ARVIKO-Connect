package org.arviko.connect.datos

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecordatorioRecargaTest {
    private val zona = ZoneId.of("America/Havana")
    private val desde = LocalDate.of(2026, 12, 29)

    @Test fun diaYHoraElegidos() {
        assertEquals(desde.atTime(9, 0).atZone(zona).toInstant().toEpochMilli(), AvisoRecarga.momento(desde, zona))
        assertEquals(LocalDate.of(2026, 12, 28).atTime(21, 0).atZone(zona).toInstant().toEpochMilli(),
            AvisoRecarga.momento(desde, zona, hora = 21, diasAntes = 1))
    }

    @Test fun valoresRarosVuelvenAlDefecto() {
        val c = RuntimeEnvironment.getApplication()
        AvisoRecarga.elegir(c, 3, 9)
        assertEquals(9, AvisoRecarga.hora(c))
        assertEquals(0, AvisoRecarga.diasAntes(c))
        AvisoRecarga.elegir(c, 18, 2)
        assertEquals(18, AvisoRecarga.hora(c))
        assertEquals(2, AvisoRecarga.diasAntes(c))
    }

    @Test fun textoSegunLosDiasQueFaltan() {
        assertEquals("Ya puedes recargar", AvisoRecarga.textoAviso(desde, desde).first)
        assertEquals("Mañana, 29 de diciembre de 2026, ETECSA te deja recargar de nuevo.", AvisoRecarga.textoAviso(desde, desde.minusDays(1)).second)
        assertEquals("El 29 de diciembre de 2026 (en 2 días) ETECSA te deja recargar de nuevo.", AvisoRecarga.textoAviso(desde, desde.minusDays(2)).second)
    }
}
