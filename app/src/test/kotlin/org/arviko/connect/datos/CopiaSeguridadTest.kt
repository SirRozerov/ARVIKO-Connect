package org.arviko.connect.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Datos INVENTADOS para la prueba. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CopiaSeguridadTest {
    private val copia = Copia(
        destinatarios = listOf(Destinatario("51234567", "Mamá", 3, 1000)),
        cuentas = listOf(CuentaSinClave("prueba@nauta.com.cu", "Mía", TipoCuenta.WIFI)),
        recargas = listOf(RecargaApuntada(subId = 1, diaEpoca = 20_000, importeCup = 360)),
        compras = listOf(CompraApuntada(subId = 1, productoId = "comb-360", nombre = "Combinado 6 GB", centimos = 36000, fechaMs = 5)),
        favoritos = listOf("c:SALDO", "p:comb-360"),
        avisos = mapOf("saldo_bajo" to true, "umbral_cup" to 100L),
    )

    @Test fun idaYVuelta() {
        val leida = CopiaSeguridad.deJson(CopiaSeguridad.aJson(copia, 0))
        assertEquals(copia.copy(recargas = copia.recargas, compras = copia.compras), leida)
    }

    @Test fun nuncaLlevaContrasenas() {
        val json = CopiaSeguridad.aJson(copia, 0).lowercase()
        listOf("contrasena", "password", "clave", "pin", "iv").forEach { assertFalse(it, Regex("\\\"$it").containsMatchIn(json)) }
    }

    @Test fun descartaLoRaro() {
        val malo = """{"app":"ARVIKO Connect","version":1,
            "destinatarios":[{"numero":"123","alias":"x"},{"numero":"61234567","alias":"ok"}],
            "cuentas_nauta":[{"usuario":"alguien@gmail.com","tipo":"WIFI"}],
            "recargas":[{"dia":1,"importeCup":-5}],
            "avisos":{"umbral_cup":7,"otra":true,"paquetes":true}}"""
        val c = CopiaSeguridad.deJson(malo)
        assertEquals(listOf("61234567"), c.destinatarios.map { it.numero })
        assertTrue(c.cuentas.isEmpty()); assertTrue(c.recargas.isEmpty())
        assertEquals(mapOf<String, Any>("paquetes" to true), c.avisos)
    }

    @Test(expected = IllegalArgumentException::class) fun otroArchivoNo() { CopiaSeguridad.deJson("""{"app":"otra"}""") }
}
