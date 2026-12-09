package org.arviko.connect.ui

import org.arviko.connect.core.catalog.Contenido
import org.arviko.connect.core.designsystem.escalaLetra
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatoTest {
    @Test fun fechaCortaGiraLaFecha() = assertEquals("08-12-2026", fechaCorta("2026-12-08"))

    @Test fun precioSinDecimalesInutiles() {
        assertEquals("120", precioTexto(120.0))
        assertEquals("4,50", precioTexto(4.5))
    }

    @Test fun resumenDelContenido() {
        assertEquals(listOf("2 GB", "15 min", "20 SMS"), Contenido(datosMb = 2048, vozMin = 15, sms = 20).resumen())
        assertEquals(listOf("4,5 GB"), Contenido(datosMb = 4608).resumen())
        assertEquals(listOf("600 MB"), Contenido(datosMb = 600).resumen())
        assertEquals(listOf("60 h", "2 Mbps"), Contenido(horas = 60, velocidadMbps = 2.0).resumen())
    }

    @Test fun letraGrandeNoPasaDeDosVeces() {
        assertEquals(1.15f, escalaLetra(1f, true), 0.001f)
        assertEquals(1f, escalaLetra(1f, false), 0.001f)
        assertEquals(2f, escalaLetra(1.9f, true), 0.001f)
        assertEquals(2.5f, escalaLetra(2.5f, true), 0.001f)
    }

    @Test fun cantidadesDelSaldo() {
        assertEquals(245.5, cantidad("245,50")!!, 0.0001)
        assertEquals(1200.0, cantidad("1.200,00")!!, 0.0001)
        assertEquals(null, cantidad("Sin bono"))
        assertEquals("245,50", cantidadTexto(245.5))
        assertEquals("0,00", cantidadTexto(0.0))
    }
}
