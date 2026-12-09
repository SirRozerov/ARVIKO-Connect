package org.arviko.connect.core.parser

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Textos del menú *133# copiados de capturas del 9 dic 2026 (solo el texto de ETECSA, sin datos personales). */
class MenuUssdTest {
    @Test fun menuPrincipal() {
        val p = MenuUssd.leer("Seleccione la opcion deseada\n1 Datos\n2 SMS\n3 Voz\n4 Plan Amigos") as MenuUssd.Pantalla.Menu
        assertEquals("Seleccione la opcion deseada", p.titulo)
        assertEquals(listOf("Datos", "SMS", "Voz", "Plan Amigos"), p.opciones.map { it.texto })
    }

    @Test fun planesConPrecios() {
        val p = MenuUssd.leer("1 4.5GB x 240.00\n2 2GB +15min +20SMS x 120.00\n3 4GB +35min +40SMS x 240.00\n4 6GB +60min +70SMS x 360.00\n0 Menu")
            as MenuUssd.Pantalla.Menu
        assertEquals(5, p.opciones.size)
        assertEquals(36000L, MenuUssd.precioCentimos(p.opciones[3].texto))
        assertEquals(Pair(0, "Menu"), p.opciones.last().let { it.tecla to it.texto })
    }

    @Test fun vozConDecimales() {
        val p = MenuUssd.leer("1 5 MIN x 37.50\n2 10 MIN x 72.50\n0 Menu") as MenuUssd.Pantalla.Menu
        assertEquals(3750L, MenuUssd.precioCentimos(p.opciones[0].texto))
    }

    @Test fun confirmacionPlanDiario() {
        val p = MenuUssd.leer("¿Desea comprar un Plan Diario de 200 MB x 25.00? Marque 1 para confirmar.")
        assertTrue(p is MenuUssd.Pantalla.Confirmacion)
        p as MenuUssd.Pantalla.Confirmacion
        assertEquals(1, p.tecla); assertEquals(2500L, p.precio)
    }

    @Test fun confirmacionToDus() {
        val p = MenuUssd.leer("¿Desea comprar un Plan toDus x 25.00? Marque 1 para confirmar.") as MenuUssd.Pantalla.Confirmacion
        assertEquals(2500L, p.precio)
    }

    @Test fun textoSueltoNoEsMenu() = assertTrue(MenuUssd.leer("Saldo: 250.00 CUP.") is MenuUssd.Pantalla.Otra)

    /** Las tres confirmaciones vistas al marcar los códigos encadenados (9 dic 2026, canceladas sin gasto). */
    @Test fun confirmacionesRealesConTextosDistintos() {
        listOf(
            "¿Desea comprar un Plan Diario de 200 MB x 25.00? Marque 1 para confirmar." to 2500L,
            "¿Desea comprar el plan de 20 SMS x 15.00? Marque 1 para confirmar." to 1500L,
            "¿Desea comprar el Plan de 2GB +15min + 20 SMS + bono.cu x 120.00 CUP? Marque 1 para confirmar." to 12000L,
        ).forEach { (texto, centimos) ->
            val p = MenuUssd.leer(texto) as MenuUssd.Pantalla.Confirmacion
            assertEquals(1, p.tecla); assertEquals(centimos, p.precio, texto)
        }
    }
}
