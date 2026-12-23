package org.arviko.connect.ui

import org.arviko.connect.core.designsystem.Traje
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.Preferencias
import org.arviko.connect.datos.SesionPasada
import org.arviko.connect.widget.DatosWidget
import org.arviko.connect.widget.WidgetSaldo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class Ideas612Test {
    private val app get() = RuntimeEnvironment.getApplication()
    private val z = ZoneId.of("America/Havana")
    private fun ms(d: LocalDate) = d.atTime(10, 0).atZone(z).toInstant().toEpochMilli()

    @Test fun elComprobanteNoLlevaSaldoYTapaElNumero() {
        val r = interpretarTransferencia("Usted ha transferido 120 CUP al numero 51234567. Saldo principal 110.6 CUP, linea activa hasta 2027-10-23", 120, "5*****67")
        val comp = r.comprobante!!
        assertEquals(120_00L, comp.montoCentimos)
        assertEquals("5*****67", comp.destinoOculto)
        assertNull(interpretarTransferencia("Transferencia de saldo fallida. Ud tiene solo 114.6 CUP.", 120, "5*****67").comprobante)
        val bmp = imagenComprobante(comp, Traje.NORMAL, z)
        assertEquals(720, bmp.width)
        val intent = compartirComprobante(app, comp, Traje.NORMAL)
        val dentro = intent.getParcelableExtra(android.content.Intent.EXTRA_INTENT, android.content.Intent::class.java)!!
        assertEquals("Te transferí 120,00 CUP.", dentro.getStringExtra(android.content.Intent.EXTRA_TEXT))
    }

    @Test fun laVerificacionSoloPasaDelLimite() {
        Preferencias.ponerLimiteVerificar(app, 0)
        assertFalse(Preferencias.pideVerificar(app, 1_000_000_00))
        Preferencias.ponerLimiteVerificar(app, 500)
        assertFalse(Preferencias.pideVerificar(app, 499_99))
        assertTrue(Preferencias.pideVerificar(app, 500_00))
        app.getSharedPreferences(Preferencias.ARCHIVO, 0).edit().putLong("limite_verificar", 7).commit()
        assertEquals("Un valor raro guardado cuenta como apagado", 0L, Preferencias.limiteVerificar(app))
    }

    @Test fun pegarCodigoSoloTomaCifrasYLasAgrupa() {
        assertEquals("12345678901234", codigoRecarga("Código: 1234-5678-9012-34"))
        assertNull(codigoRecarga("hola 123"))
        assertNull(codigoRecarga("1".repeat(21)))
        assertEquals("1234 5678 9012 34", enBloques("12345678901234"))
        val cm = app.getSystemService(android.content.ClipboardManager::class.java)
        cm.setPrimaryClip(android.content.ClipData.newPlainText("x", "1234 5678 9012 34"))
        assertEquals("12345678901234", codigoDelPortapapeles(app))
    }

    @Test fun proximosDiasOrdenadosYSoloLoQueViene() {
        val hoy = LocalDate.of(2026, 12, 11)
        val ultimas = mapOf(
            "SALDO" to ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "*222#",
                respuesta = "Saldo: 30.00 CUP. Linea activa hasta 13-12-26.", fechaMs = ms(hoy.minusDays(2))),
        )
        val l = proximosDias(ultimas, hoy.plusDays(1), hoy)
        assertEquals(listOf("Podrás recargar", "Vence tu línea"), l.map { it.titulo })
        assertEquals("Ya puedes recargar", proximosDias(ultimas, hoy, hoy).first().titulo)
        assertEquals("mañana", cuandoTexto(l[0].fecha, hoy))
        assertEquals("en 2 días · 13 dic 2026", cuandoTexto(l[1].fecha, hoy))
        assertTrue(proximosDias(ultimas, hoy.minusDays(1), hoy.plusDays(5)).isEmpty())
    }

    @Test fun resumenDelMesSoloDeEseMes() {
        val nov = YearMonth.of(2026, 11)
        val dentro = ms(LocalDate.of(2026, 11, 20)); val fuera = ms(LocalDate.of(2026, 12, 2))
        val consultas = listOf(dentro, dentro, fuera).map { ConsultaGuardada(subId = -1, tipo = "SALDO", codigo = "x", respuesta = "", fechaMs = it) }
        val compras = listOf(CompraApuntada(subId = -1, productoId = "d", nombre = "Plan Diario", centimos = 25_00, fechaMs = dentro),
            CompraApuntada(subId = -1, productoId = "d", nombre = "Plan Diario", centimos = 25_00, fechaMs = fuera))
        val r = resumenMes(nov, consultas, compras, listOf(SesionPasada("Móvil", dentro, dentro + 90 * 60_000L)), z)
        assertEquals(ResumenMes(nov, 2, 1, 25_00, 90), r)
        assertEquals(listOf("2 consultas", "1 compra pedida · 25,00 CUP", "1 h 30 min en Nauta"), lineasResumen(r, false))
        assertEquals("1 compra pedida", lineasResumen(r, true)[1])
        assertTrue(tocaResumen(LocalDate.of(2026, 12, 1), null))
        assertFalse(tocaResumen(LocalDate.of(2026, 12, 1), "2026-11"))
        assertFalse(tocaResumen(LocalDate.of(2026, 12, 4), null))
    }

    @Test fun elWidgetTapaElDineroPeroNoLoDemas() {
        val d = WidgetSaldo.ocultarMontos(DatosWidget("120,50 CUP", "Sin bono", "Ya puedes recargar", "x", "Datos: 2 GB"))
        assertEquals("•••• CUP", d.saldo)
        assertEquals("Sin bono", d.bono)
        assertEquals("Datos: 2 GB", d.datos)
    }

    @Test fun lasPreferenciasNuevasEmpiezanComoAntes() {
        Preferencias.borrar(app)
        assertFalse(Preferencias.ocultarMontos(app)); assertTrue(Preferencias.vibrar(app))
        assertFalse(Preferencias.contadorEnBarra(app)); assertFalse(Preferencias.modoSencillo(app))
        assertEquals(0L, Preferencias.limiteVerificar(app))
        assertNotNull(Preferencias.ARCHIVO)
    }
}
