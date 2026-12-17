package org.arviko.connect.ui

import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.datos.FechasEspeciales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay
import kotlin.random.Random

class Version12Test {
    private fun traje(fecha: String, cumple: MonthDay? = null, instalacion: LocalDate? = null) =
        FechasEspeciales.trajeDe(LocalDate.parse(fecha), cumple, instalacion)

    @Test fun navidadDel20DeDiciembreAl6DeEnero() {
        assertNull(traje("2026-12-19"))
        assertEquals(Traje.GORRO_NAVIDAD, traje("2026-12-20"))
        assertEquals(Traje.GORRO_NAVIDAD, traje("2026-12-31"))
        assertEquals(Traje.GORRO_NAVIDAD, traje("2027-01-06"))
        assertNull(traje("2027-01-07"))
    }

    @Test fun sanValentinYDomingosQueCambian() {
        assertEquals(Traje.CORAZON, traje("2027-02-14"))
        assertNull(traje("2027-02-15"))
        assertEquals(LocalDate.parse("2026-05-10"), FechasEspeciales.diaDeLasMadres(2026))
        assertEquals(LocalDate.parse("2027-05-09"), FechasEspeciales.diaDeLasMadres(2027))
        assertEquals(LocalDate.parse("2026-06-21"), FechasEspeciales.diaDeLosPadres(2026))
        assertEquals(LocalDate.parse("2027-06-20"), FechasEspeciales.diaDeLosPadres(2027))
        assertEquals(Traje.FLOR, traje("2026-05-10"))
        assertNull(traje("2026-05-03"))
        assertEquals(Traje.CORBATA, traje("2026-06-21"))
        assertNull(traje("2026-06-14"))
    }

    @Test fun cumpleanosDel29DeFebrero() {
        val c = MonthDay.of(2, 29)
        assertEquals(Traje.GORRO_FIESTA, traje("2028-02-29", c))
        assertNull(traje("2028-02-28", c))
        assertEquals(Traje.GORRO_FIESTA, traje("2027-02-28", c))
        assertNull(traje("2027-03-01", c))
    }

    @Test fun cumpleanosGanaANavidadYAniversarioSoloDesdeElAnoSiguiente() {
        assertEquals(Traje.GORRO_FIESTA, traje("2026-12-24", MonthDay.of(12, 24)))
        val instalada = LocalDate.parse("2026-03-10")
        assertNull(traje("2026-03-10", instalacion = instalada))
        assertEquals(Traje.GORRO_FIESTA, traje("2027-03-10", instalacion = instalada))
    }

    @Test fun saludoSegunLaHora() {
        assertEquals(EstadoMascota.DORMIDO, escenaDeHora(4))
        assertEquals(EstadoMascota.SUENO, escenaDeHora(5))
        assertEquals(EstadoMascota.SUENO, escenaDeHora(8))
        assertTrue(escenaDeHora(9) in listOf(EstadoMascota.ALEGRE, EstadoMascota.GUINO))
        assertTrue(escenaDeHora(20) in listOf(EstadoMascota.ALEGRE, EstadoMascota.GUINO))
        assertEquals(EstadoMascota.DORMIDO, escenaDeHora(21))
        assertEquals(EstadoMascota.DORMIDO, escenaDeHora(0))
    }

    @Test fun tocarEsperaUnSegundoYNoRepiteFrase() {
        val t = ToquesArviko(Random(7))
        var anterior = t.tocar(10_000)!!
        assertNull("antes de 1 s no reacciona", t.tocar(10_500))
        var ahora = 10_000L
        repeat(30) {
            ahora += 3_000
            val r = t.tocar(ahora)!!
            assertNotEquals(anterior.second, r.second)
            assertNotEquals(anterior.first, r.first)
            assertTrue(r.first in REACCIONES)
            anterior = r
        }
    }

    @Test fun cincoToquesSeguidosDanCosquillas() {
        val t = ToquesArviko(Random(1))
        val respuestas = (0 until 5).map { t.tocar(1_000L + it * 1_100L) }
        assertFalse(respuestas.take(4).any { it?.second == FRASE_COSQUILLAS })
        assertEquals(EstadoMascota.RIE to FRASE_COSQUILLAS, respuestas[4])
        assertEquals(20, FRASES_ARVIKO.toSet().size)
    }
}

class VentanitaBordesTest {
    private val alBorde = org.arviko.connect.red.Ventanita.Companion::alBorde

    @Test fun sePegaAlLadoMasCercano() {
        assertEquals(8 to 900, alBorde(100, 900, 200, 80, 1080, 2400, 8))
        assertEquals(872 to 900, alBorde(700, 900, 200, 80, 1080, 2400, 8))
    }

    @Test fun cercaDeArribaOAbajoVaALaEsquina() {
        assertEquals(8 to 8, alBorde(50, 120, 200, 80, 1080, 2400, 8))
        assertEquals(872 to 2312, alBorde(900, 2200, 200, 80, 1080, 2400, 8))
        assertEquals(8 to 8, alBorde(-300, -500, 200, 80, 1080, 2400, 8))
    }
}

class AnimacionesInterfazTest {
    @Test fun partirCifraSoloConUnNumero() {
        assertEquals(1.5 to " GB", partirCifra("1,5 GB"))
        assertEquals(245.5 to "", partirCifra("245,50"))
        assertEquals(1234.0 to " MB", partirCifra("1.234 MB"))
        assertNull(partirCifra("44 h 52 min"))
        assertNull(partirCifra("Sin plan"))
    }

    @Test fun cuentaConLosMismosDecimales() {
        assertEquals("1,5", cifraConDecimales(1.46, 1))
        assertEquals("245,50", cifraConDecimales(245.5, 2))
        assertEquals("30", cifraConDecimales(29.6, 0))
    }
}
