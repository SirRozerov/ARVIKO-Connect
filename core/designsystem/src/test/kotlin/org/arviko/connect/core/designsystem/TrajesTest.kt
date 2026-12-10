package org.arviko.connect.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class TrajesTest {
    private fun xy(k: Long) = (k shr 32).toInt() to (k and 0xffffffff).toInt()

    @Test fun cadaTrajeCambiaElDibujoEnTodasLasEscenas() {
        for (e in EstadoMascota.entries) for (f in 0 until e.fotogramas) {
            val normal = pixeles(e, f)
            for (t in Traje.entries.drop(1)) {
                val vestido = pixeles(e, f, t)
                assertNotEquals("$t no se ve en $e/$f", normal, vestido)
                vestido.keys.map(::xy).forEach { (x, y) -> assertTrue("$t/$e/$f fuera: $x,$y", x in 0..31 && y in 0..31) }
            }
        }
    }

    @Test fun elTrajeNormalEsElDibujoDeSiempre() = assertEquals(pixeles(EstadoMascota.ALEGRE, 0), pixeles(EstadoMascota.ALEGRE, 0, Traje.NORMAL))

    @Test fun guardaLaHojaDeTrajes() {
        val escala = 6
        val hoja = BufferedImage(32 * escala * Traje.entries.size, 32 * escala, BufferedImage.TYPE_INT_ARGB)
        Traje.entries.forEachIndexed { i, t ->
            pixeles(EstadoMascota.ALEGRE, 0, t).forEach { (k, c) ->
                val (x, y) = xy(k)
                val argb = (c.alpha * 255).toInt() shl 24 or ((c.red * 255).toInt() shl 16) or ((c.green * 255).toInt() shl 8) or (c.blue * 255).toInt()
                for (dx in 0 until escala) for (dy in 0 until escala) hoja.setRGB(i * 32 * escala + x * escala + dx, y * escala + dy, argb)
            }
        }
        val dir = File(System.getProperty("user.dir"), "build/trajes").apply { mkdirs() }
        ImageIO.write(hoja, "png", File(dir, "trajes.png"))
    }
}
