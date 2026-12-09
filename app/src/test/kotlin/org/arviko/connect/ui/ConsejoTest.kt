package org.arviko.connect.ui

import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.datos.CompraApuntada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Mejora 10: el consejo solo usa precios comprobados y solo sale cuando de verdad conviene. Datos ficticios. */
class ConsejoTest {
    private val zona = ZoneId.of("America/Havana")
    private val hoy = LocalDate.of(2026, 12, 20)
    private val planes = CargadorCatalogo.incluido().planes
    private fun diaria(dia: Int) = CompraApuntada(0, 1, "datos-diaria-25", "Plan Diario 200 MB", 2500,
        LocalDate.of(2026, 12, dia).atTime(10, 0).atZone(zona).toInstant().toEpochMilli())

    @Test fun diezDiariosSugierenElPlanMasBaratoQueTraeMas() {
        val t = consejoDelMes((1..10).map(::diaria), planes, hoy, zona)
        assertEquals("Este mes pediste 10 planes de datos por 250 CUP. «Combinado 2 GB» cuesta 120 CUP, trae más datos y dura 35 días.", t)
    }

    @Test fun conPocoNoHayConsejo() {
        assertNull(consejoDelMes((1..3).map(::diaria), planes, hoy, zona))
        // Lo del mes pasado no cuenta.
        assertNull(consejoDelMes((1..10).map(::diaria), planes, LocalDate.of(2027, 1, 5), zona))
    }

    @Test fun preciosSinComprobarNoSeUsan() {
        val sinComprobar = planes.map { it.copy(verificado = false) }
        assertNull(consejoDelMes((1..10).map(::diaria), sinComprobar, hoy, zona))
    }
}
