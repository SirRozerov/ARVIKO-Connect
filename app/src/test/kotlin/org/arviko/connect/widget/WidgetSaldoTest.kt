package org.arviko.connect.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import org.arviko.connect.R
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.datos.AvisoRecarga
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "es-w400dp-h800dp-xhdpi")
class WidgetSaldoTest {
    private val zona = ZoneId.of("America/Havana")

    @Test fun textosConDatos() {
        val ms = LocalDate.of(2026, 12, 9).atTime(10, 30).atZone(zona).toInstant().toEpochMilli()
        val d = WidgetSaldo.datos("Saldo: 250.00 CUP.", "Bono: 120.00 CUP vence 20-12-26.",
            EstadoRecarga.Bloqueada(LocalDate.of(2026, 12, 27), estimado = false), ms, zona)
        assertEquals(DatosWidget("250,00 CUP", "120,00 CUP", "Recarga desde el 28 dic 2026", "Consultado el 9 dic, 10:30"), d)
    }

    @Test fun lineaDeDatos() {
        assertEquals("", WidgetSaldo.lineaDatos(null))
        val l = WidgetSaldo.lineaDatos("Datos: 2.1 GB + 300 MB nacionales. Vence 10-01-2027")
        org.junit.Assert.assertTrue(l, l.startsWith("Datos: 2,1 GB") || l.startsWith("Datos: 2.1 GB"))
    }

    @Test fun sinDatosNoInventa() {
        assertEquals(DatosWidget("—", "—", "Abre ARVIKO para consultar", "Sin consultas todavía"), WidgetSaldo.datos(null, null, null, null))
    }

    @Test fun avisoALas9DelDiaSiguiente() {
        val e = EstadoRecarga.Bloqueada(LocalDate.of(2026, 12, 27), estimado = false)
        assertEquals(LocalDate.of(2026, 12, 28).atTime(9, 0).atZone(zona).toInstant().toEpochMilli(), AvisoRecarga.momento(e.desde, zona))
    }

    /** Dibuja el widget tal como sale en la pantalla de inicio (capturas/widget.png). Datos inventados. */
    @Test fun captura() {
        val c = RuntimeEnvironment.getApplication()
        val d = WidgetSaldo.datos("Saldo: 250.00 CUP.", "Bono: 120.00 CUP vence 20-12-26.",
            EstadoRecarga.Bloqueada(LocalDate.of(2026, 12, 27), estimado = false),
            LocalDate.of(2026, 12, 9).atTime(10, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        val rv = RemoteViews(c.packageName, R.layout.widget_saldo).apply {
            setTextViewText(R.id.widget_saldo, d.saldo); setTextViewText(R.id.widget_bono, d.bono)
            setTextViewText(R.id.widget_recarga, d.recarga); setTextViewText(R.id.widget_actualizado, d.actualizado)
        }
        val v = rv.apply(c, FrameLayout(c))
        val densidad = c.resources.displayMetrics.density
        val ancho = (320 * densidad).toInt()
        val alto = (140 * densidad).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(alto, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, ancho, alto)
        val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(0xFF3A3F5C.toInt()); v.draw(this) }
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "widget.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** El widget pequeño tal como sale (capturas-mejoras/5-widget-mini.png). Datos inventados. */
    @Test fun capturaMini() {
        val c = RuntimeEnvironment.getApplication()
        val rv = RemoteViews(c.packageName, R.layout.widget_mini).apply {
            setTextViewText(R.id.mini_saldo, "250 CUP"); setTextViewText(R.id.mini_linea, "Datos: 1,9 GB · vence 24 dic")
        }
        val v = rv.apply(c, FrameLayout(c))
        val densidad = c.resources.displayMetrics.density
        val ancho = (160 * densidad).toInt(); val alto = (64 * densidad).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(alto, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, ancho, alto)
        val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(0xFF3A3F5C.toInt()); v.draw(this) }
        val dir = File(System.getProperty("capturas.dir")?.let { "$it/../capturas-mejoras" } ?: "build/capturas-mejoras").apply { mkdirs() }
        File(dir, "5-widget-mini.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun elPequenoEnsenaDatosOLaRecarga() {
        val sinDatos = WidgetSaldo.datos("Saldo: 250.00 CUP.", null, EstadoRecarga.Disponible(estimado = false), null, ZoneId.of("America/Havana"))
        assertEquals("Ya puedes recargar", WidgetSaldo.lineaMini(sinDatos))
        val conDatos = sinDatos.copy(datos = "Datos: 2 GB")
        assertEquals("Datos: 2 GB", WidgetSaldo.lineaMini(conDatos))
    }
}

class AlertasTest {
    @Test fun umbralYMomento() {
        org.junit.Assert.assertTrue(org.arviko.connect.datos.Alertas.esBajo(4999, 50))
        org.junit.Assert.assertFalse(org.arviko.connect.datos.Alertas.esBajo(5000, 50))
        val z = ZoneId.of("America/Havana")
        assertEquals(LocalDate.of(2027, 1, 13).atTime(9, 0).atZone(z).toInstant().toEpochMilli(),
            org.arviko.connect.datos.Alertas.momentoAviso(LocalDate.of(2027, 1, 15), zona = z))
    }

    @Test fun celebraSoloSiSube() {
        org.junit.Assert.assertTrue(org.arviko.connect.ui.saldoSubio("Saldo: 10.00 CUP.", "Saldo: 370.00 CUP."))
        org.junit.Assert.assertFalse(org.arviko.connect.ui.saldoSubio("Saldo: 370.00 CUP.", "Saldo: 365.00 CUP."))
        org.junit.Assert.assertFalse(org.arviko.connect.ui.saldoSubio(null, "Saldo: 365.00 CUP."))
    }

    @Test fun animoSegunElUmbral() {
        assertEquals(org.arviko.connect.ui.Animo.PREOCUPADO, org.arviko.connect.ui.animoSaldo("Saldo: 20.00 CUP.", 50))
        assertEquals(org.arviko.connect.ui.Animo.CONTENTO, org.arviko.connect.ui.animoSaldo("Saldo: 250.00 CUP.", 50))
        assertEquals(org.arviko.connect.ui.Animo.SIN_DATOS, org.arviko.connect.ui.animoSaldo(null, 50))
    }
}

class RedTest {
    @Test fun generaciones() {
        assertEquals("2G", org.arviko.connect.ui.generacion(android.telephony.TelephonyManager.NETWORK_TYPE_EDGE))
        assertEquals("3G", org.arviko.connect.ui.generacion(android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP))
        assertEquals("4G", org.arviko.connect.ui.generacion(android.telephony.TelephonyManager.NETWORK_TYPE_LTE))
        assertEquals(null, org.arviko.connect.ui.generacion(android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN))
        assertEquals("Sin señal", org.arviko.connect.ui.textoNivel(0))
        assertEquals("Señal: no disponible", org.arviko.connect.ui.textoNivel(null))
    }

}
