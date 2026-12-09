package org.arviko.connect.core.designsystem

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class MascotaTest {
    private fun xy(k: Long) = (k shr 32).toInt() to (k and 0xffffffff).toInt()

    @Test fun todosLosFotogramasCabenEnLaRejilla() {
        for (e in EstadoMascota.entries) for (f in 0 until e.fotogramas) {
            val px = pixeles(e, f)
            assertTrue("$e/$f vacío", px.size > 150)
            px.keys.map(::xy).forEach { (x, y) -> assertTrue("$e/$f fuera: $x,$y", x in 0..31 && y in 0..31) }
        }
    }

    @Test fun cadaEscenaSeMueve() {
        for (e in EstadoMascota.entries) {
            val distintos = (0 until e.fotogramas).map { pixeles(e, it) }.toSet()
            assertTrue("$e no se anima", distintos.size > 1)
        }
    }

    @Test fun laPoseQuietaDistingueCadaEmocion() {
        val quietas = EstadoMascota.entries.map { pixeles(it, 0) }
        for (i in quietas.indices) for (j in i + 1 until quietas.size) assertNotEquals(quietas[i], quietas[j])
    }

    /** Una fila por estado y una columna por fotograma, ampliado ×8, para revisarla a ojo. */
    @Test fun guardaLaHojaDeFotogramas() {
        val z = 8; val max = EstadoMascota.entries.maxOf { it.fotogramas }
        val img = BufferedImage(max * 32 * z, EstadoMascota.entries.size * 32 * z, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.color = java.awt.Color(0x0B, 0x10, 0x26); g.fillRect(0, 0, img.width, img.height)
        EstadoMascota.entries.forEachIndexed { fila, e ->
            for (f in 0 until e.fotogramas) for ((k, c) in pixeles(e, f)) {
                val (x, y) = xy(k)
                g.color = java.awt.Color(c.red, c.green, c.blue, c.alpha)
                g.fillRect((f * 32 + x) * z, (fila * 32 + y) * z, z, z)
            }
        }
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        ImageIO.write(img, "png", File(dir, "0-mascota-fotogramas.png"))
    }

    /**
     * Pose del icono de la app: ARVIKO de frente con su antena (fotograma 7 de VACIO sin la caja).
     * Lo lee herramientas/icono.py para dibujar el icono vectorial: «x y #RRGGBB» por línea.
     */
    @Test fun guardaLosPixelesDelIcono() {
        val metal = androidx.compose.ui.graphics.Color(0xFFC8D2E6)
        val lineas = pixeles(EstadoMascota.VACIO, 7).filterValues { it != metal }.map { (k, c) ->
            val (x, y) = xy(k)
            "%d %d #%02X%02X%02X".format(x, y, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
        }
        assertTrue(lineas.size > 150)
        val dir = File(System.getProperty("capturas.dir") ?: "build/capturas").apply { mkdirs() }
        File(dir, "mascota-icono.txt").writeText(lineas.joinToString("\n") + "\n")
    }
}
