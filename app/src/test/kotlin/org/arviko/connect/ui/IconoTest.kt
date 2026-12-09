package org.arviko.connect.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import org.robolectric.RuntimeEnvironment
import org.arviko.connect.R
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Dibuja el icono adaptable (redondo y cuadrado), el monocromo y la pantalla de arranque en PNG
 * para revisarlos sin teléfono. Se guardan en capturas/ (fuera de Git).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "xxxhdpi")
class IconoTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }

    private fun capa(id: Int) = checkNotNull(ctx.getDrawable(id))

    /** Las capas miden 108; la máscara deja ver las 72 del centro. */
    private fun icono(tam: Int, mascara: (Float) -> Path, capas: List<Int>, fondo: Int? = null): Bitmap {
        val bmp = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (fondo != null) c.drawColor(fondo)
        c.clipPath(mascara(tam.toFloat()))
        val lado = (tam * 1.5f).toInt(); val desp = -(lado - tam) / 2
        capas.forEach { id -> capa(id).apply { setBounds(desp, desp, desp + lado, desp + lado); draw(c) } }
        return bmp
    }

    private fun circulo(t: Float) = Path().apply { addCircle(t / 2, t / 2, t / 2, Path.Direction.CW) }
    private fun cuadrado(t: Float) = Path().apply { addRoundRect(RectF(0f, 0f, t, t), t * 0.22f, t * 0.22f, Path.Direction.CW) }

    private fun guardar(b: Bitmap, nombre: String) =
        File(dir, nombre).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun guardaElIcono() {
        val capas = listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)
        val claro = Color.rgb(0xF2, 0xEE, 0xE8)
        // Hoja: redondo y cuadrado grandes, y los tamaños reales en el teléfono.
        val hoja = Bitmap.createBitmap(1500, 640, Bitmap.Config.ARGB_8888)
        val c = Canvas(hoja); c.drawColor(claro)
        c.drawBitmap(icono(512, ::circulo, capas), 60f, 60f, null)
        c.drawBitmap(icono(512, ::cuadrado, capas), 640f, 60f, null)
        val x = 1340f
        listOf(192, 144, 96).forEachIndexed { i, t -> c.drawBitmap(icono(t, ::circulo, capas), x - t / 2, 40f + i * 210f, null) }
        guardar(hoja, "5-icono.png")
        // Monocromo (Android 13+, iconos con el color del tema): blanco sobre un fondo de muestra.
        guardar(icono(512, ::circulo, listOf(R.drawable.ic_launcher_monochrome), Color.rgb(0x3B, 0x34, 0x6B)), "5-icono-monocromo.png")
        assertNotNull(capa(R.mipmap.ic_launcher))
    }

    /** Arranque (Android 12+): fondo casi negro e icono de 240 dp en el centro; último fotograma. */
    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi") fun guardaLaPantallaDeArranque() {
        val m = ctx.resources.displayMetrics
        val ancho = (411 * m.density).toInt(); val alto = (891 * m.density).toInt()
        val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp); c.drawColor(Color.rgb(1, 2, 11))
        val lado = (240 * m.density).toInt()
        capa(R.drawable.ic_launcher_foreground).apply {
            setBounds((ancho - lado) / 2, (alto - lado) / 2, (ancho + lado) / 2, (alto + lado) / 2); draw(c)
        }
        assertNotNull(capa(R.drawable.splash_animado))
        guardar(bmp, "6-arranque.png")
    }
}
