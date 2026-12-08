package org.arviko.connect.core.catalog

import org.arviko.connect.core.model.Moneda
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ValidadorCatalogoTest {
    private val catalogo = CargadorCatalogo.incluido()

    @Test
    fun `el catalogo incluido es valido`() {
        assertEquals(emptyList<String>(), ValidadorCatalogo.validar(catalogo))
    }

    @Test
    fun `los planes Extra no se pueden comprar con saldo`() {
        catalogo.planes.filter { it.categoria == CategoriaPlan.EXTRA }
            .forEach { assertTrue(Canal.USSD_133 !in it.canales, "Plan ${it.id} no debe ofrecer *133#") }
    }

    @Test
    fun `los planes en USD no se ofrecen por USSD`() {
        catalogo.planes.filter { it.moneda == Moneda.USD }
            .forEach { assertTrue(Canal.USSD_133 !in it.canales, it.id) }
    }

    @Test
    fun `un plan sin canales es un error`() {
        val malo = catalogo.copy(planes = listOf(catalogo.planes.first().copy(canales = emptyList())))
        assertTrue(ValidadorCatalogo.validar(malo).any { "sin canales" in it })
    }

    @Test
    fun `un atajo de compra por 133 es un error`() {
        val atajo = catalogo.codigos.first().copy(id = "atajo", codigo = "*133*1*2#")
        val malo = catalogo.copy(codigos = catalogo.codigos + atajo)
        assertTrue(ValidadorCatalogo.validar(malo).any { "atajos de compra" in it })
    }

    @Test
    fun `fechas, urls y marcadores incorrectos se detectan`() {
        val plan = catalogo.planes.first().copy(fuenteUrl = "http://inseguro", fuenteFecha = "15/01/2026")
        val plantilla = catalogo.plantillasOperacion.first().copy(plantilla = "*234*{secreto}#")
        val malo = catalogo.copy(planes = listOf(plan), plantillasOperacion = listOf(plantilla))
        val errores = ValidadorCatalogo.validar(malo)
        assertTrue(errores.any { "https" in it })
        assertTrue(errores.any { "fecha no válida" in it })
        assertTrue(errores.any { "marcadores desconocidos" in it })
    }

    @Test
    fun `ids repetidos y dominios ajenos se detectan`() {
        val malo = catalogo.copy(
            planes = catalogo.planes + catalogo.planes.first(),
            portalWifi = PortalWifi(listOf("secure.etecsa.net", "evil.example.com")),
        )
        val errores = ValidadorCatalogo.validar(malo)
        assertTrue(errores.any { "repetidos" in it })
        assertTrue(errores.any { "fuera de ETECSA" in it })
    }

    @Test
    fun `una huella con formato incorrecto se detecta`() {
        val app = AppOficial("x", "X", "cu.x.app", listOf("ZZ"))
        val errores = ValidadorCatalogo.validar(catalogo.copy(appsOficiales = listOf(app)))
        assertTrue(errores.any { "huella no válida" in it })
    }
}
