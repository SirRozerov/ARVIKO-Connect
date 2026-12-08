package org.arviko.connect.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * ARVIKO en Connect: el mismo personaje pixel-art de la familia (rejilla de 32×32, lado sombreado en
 * «falso 3D», pico de estrella del logo), dibujado con rectángulos, sin imágenes. El cuerpo es el de
 * ARVIKO Shop; lo propio de Connect es la antena con su bolita violeta y estas cuatro escenas.
 *
 * Con «Reducir animaciones» (o sin animaciones en Android) ARVIKO aparece quieto en el primer
 * fotograma, que ya cuenta la emoción.
 */
enum class EstadoMascota(val descripcion: String, val fotogramas: Int, val msPorFotograma: Long, val vueltas: Int) {
    /** Sin fin, solo mientras se carga algo. */
    CARGANDO("ARVIKO busca señal", 6, 220, 0),
    EXITO("ARVIKO celebra: todo salió bien", 6, 150, 3),
    ERROR("ARVIKO se preocupa: algo salió mal", 4, 300, 3),
    VACIO("ARVIKO mira a su alrededor: aquí no hay nada todavía", 8, 320, 2),
}

private val CUERPO = Color(0xFF2496FF); private val SOMBRA = Color(0xFF105CC8); private val LUZ = Color(0xFF78C8FF)
private val PICO = Color(0xFF1BFBFD); private val OJO = Color(0xFF01020B); private val MEJ = Color(0xFFFF8CAA)
private val BLANCO = Color(0xFFEBF0FF); private val LADO = Color(0xFF0E46AA); private val LADO2 = Color(0xFF093080)
private val METAL = Color(0xFFC8D2E6)
private val VIOLETA = Marca.Violeta; private val MENTA = Marca.Menta; private val CORAL = Marca.Coral

@Composable
fun Mascota(estado: EstadoMascota, modifier: Modifier = Modifier, tamano: Dp = 96.dp) {
    var f by remember(estado) { mutableIntStateOf(0) }
    val quieta = sinAnimaciones()
    LaunchedEffect(estado, quieta) {
        f = 0
        if (quieta) return@LaunchedEffect
        // Las escenas que celebran o avisan dan unas vueltas y se paran: no gastan batería sin parar.
        val limite = if (estado.vueltas > 0) estado.vueltas * estado.fotogramas else Int.MAX_VALUE
        var pasos = 0
        while (pasos < limite) {
            delay(estado.msPorFotograma)
            // Sin cuadros (app en segundo plano, pantalla apagada) la animación espera aquí dormida.
            withFrameNanos { }
            pasos++
            f = pasos % estado.fotogramas
        }
    }
    // Cada fotograma se pinta una vez en 32×32 y luego solo se amplía sin suavizar (píxeles nítidos).
    val imagen = remember(estado, f) { fotograma(estado, f) }
    Canvas(modifier.size(tamano).semantics { contentDescription = estado.descripcion }) {
        drawImage(imagen, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None)
    }
}

/** Fotogramas ya dibujados (24 en total, unos 4 KB cada uno): se guardan todos. */
private val fotogramas = HashMap<Pair<EstadoMascota, Int>, ImageBitmap>()

internal fun fotograma(estado: EstadoMascota, f: Int): ImageBitmap = synchronized(fotogramas) {
    fotogramas.getOrPut(estado to f) {
        val px = pixeles(estado, f)
        val bmp = ImageBitmap(32, 32)
        val lienzo = androidx.compose.ui.graphics.Canvas(bmp)
        val pincel = Paint()
        for ((k, c) in px) {
            val x = (k shr 32).toInt(); val y = (k and 0xffffffff).toInt()
            pincel.color = c
            lienzo.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, pincel)
        }
        bmp
    }
}

/** Los píxeles de un fotograma (clave: x en los 32 bits altos, y en los bajos). Sin Android: se prueba en JVM. */
internal fun pixeles(e: EstadoMascota, f: Int): Map<Long, Color> {
    val px = LinkedHashMap<Long, Color>()
    fun put(x: Int, y: Int, c: Color) { if (x in 0..31 && y in 0..31) px[x.toLong() shl 32 or (y.toLong() and 0xffffffff)] = c }
    fun rect(x: Int, y: Int, w: Int, h: Int, c: Color) { for (i in 0 until w) for (j in 0 until h) put(x + i, y + j, c) }

    /** El cuerpo de ARVIKO (mismo dibujo que en Shop) más la antena de Connect. */
    fun cuerpo(dx: Int = 0, dy: Int = 0, ojos: String = "normal", brazoI: Int = 0, brazoD: Int = 0, pies: Int = 0, antena: Int = 0) {
        val x0 = 9 + dx; val y0 = 10 + dy
        val alto = 12
        // Antena (sello de Connect): sale del lado derecho de la cabeza; 0 tiesa, 1 caída.
        val ax = x0 + 12; val ay = y0 - 1
        if (antena == 0) { rect(ax, ay - 3, 1, 3, LADO); rect(ax - 1, ay - 6, 3, 3, VIOLETA); put(ax - 1, ay - 6, BLANCO) }
        else { put(ax, ay - 1, LADO); put(ax + 1, ay - 2, LADO); put(ax + 2, ay - 2, LADO); rect(ax + 3, ay - 3, 3, 3, VIOLETA); put(ax + 3, ay - 3, BLANCO) }
        val frente = ArrayList<Pair<Int, Int>>()
        for (j in 0 until alto) { val r = if (j == 0 || j == alto - 1) 1 else 0; for (i in r until 14 - r) frente += (x0 + i) to (y0 + j) }
        listOf(1, 3, 5).forEachIndexed { k, w -> for (i in 0 until w) frente += (x0 + 9 - w / 2 + i) to (y0 - 3 + k) }
        val yp = y0 + alto
        for (x in listOf(x0 + 2, x0 + 3, x0 + 5, x0 + 6, x0 + 8, x0 + 9, x0 + 11, x0 + 12)) {
            val larga = ((x - x0) in setOf(2, 3, 11, 12)) != (pies % 2 == 1)
            for (k in 0 until if (larga) 2 else 1) { put(x - 1, yp + k + 1, LADO2); put(x, yp + k, LADO) }
        }
        val bI = (0..1).flatMap { i -> (0..2).map { j -> (x0 - 2 + i) to (y0 + 6 - brazoI + j) } }
        bI.forEach { (x, y) -> put(x - 1, y + 1, LADO2) }
        // «Falso 3D»: la silueta corrida a la izquierda en tono oscuro hace de lado.
        frente.forEach { (x, y) -> put(x - 2, y + 1, LADO2) }
        frente.forEach { (x, y) -> put(x - 1, y, LADO) }
        bI.forEach { (x, y) -> put(x, y, LADO) }
        frente.forEach { (x, y) ->
            val yy = y - y0
            put(x, y, when {
                yy < -1 -> PICO
                yy < 0 -> CUERPO
                yy >= alto - 2 -> SOMBRA
                yy <= 1 && x - x0 >= 8 -> LUZ
                else -> CUERPO
            })
        }
        put(x0 + 9, y0 - 4, BLANCO)
        for (i in 0..1) for (j in 0..2) put(x0 + 14 + i, y0 + 6 - brazoD + j, if (i == 0) CUERPO else SOMBRA)
        val ex = x0 + 3; val ey = y0 + 4
        when (ojos) {
            "cerrados" -> { rect(ex, ey + 1, 3, 1, OJO); rect(ex + 6, ey + 1, 3, 1, OJO) }
            "arriba" -> { rect(ex + 1, ey - 1, 2, 2, OJO); rect(ex + 7, ey - 1, 2, 2, OJO) }
            "mira_izq" -> { rect(ex - 1, ey, 2, 2, OJO); rect(ex + 5, ey, 2, 2, OJO) }
            "mira_der" -> { rect(ex + 1, ey, 2, 2, OJO); rect(ex + 7, ey, 2, 2, OJO) }
            "fiesta" -> {
                for (o in listOf(ex, ex + 6)) { put(o, ey + 1, OJO); put(o + 1, ey, OJO); put(o + 2, ey + 1, OJO) }
                rect(ex + 3, ey + 3, 3, 2, OJO); put(ex + 4, ey + 4, MEJ)
            }
            "preocupado" -> {
                rect(ex, ey + 1, 2, 2, OJO); rect(ex + 6, ey + 1, 2, 2, OJO)
                put(ex - 1, ey - 1, OJO); put(ex, ey - 2, OJO); put(ex + 7, ey - 2, OJO); put(ex + 8, ey - 1, OJO)
                // Boquita ondulada.
                put(ex + 2, ey + 5, OJO); put(ex + 3, ey + 4, OJO); put(ex + 4, ey + 5, OJO); put(ex + 5, ey + 4, OJO)
            }
            else -> { rect(ex, ey, 2, 2, OJO); rect(ex + 6, ey, 2, 2, OJO) }
        }
        put(ex - 1, ey + 3, MEJ); put(ex + 9, ey + 3, MEJ)
    }

    when (e) {
        // Busca señal: mira hacia la antena, se balancea un poco y las barras de cobertura se llenan una a una.
        EstadoMascota.CARGANDO -> {
            cuerpo(dx = -3, dy = if (f % 3 == 1) -1 else 0, ojos = if (f == 5) "cerrados" else "arriba", brazoD = 1)
            for (k in 0 until 4) {
                val alto = 2 + k * 2
                rect(23 + k * 2, 26 - alto, 1, alto, if (k <= f.coerceAtMost(3)) VIOLETA else LADO2)
            }
            // Ondas que salen de la bolita de la antena.
            if (f % 2 == 1) { put(22, 0, PICO); put(21, 1, PICO) } else { put(23, 1, PICO); put(24, 2, PICO) }
        }
        // Todo bien: salta con los brazos arriba, sello menta con su ✓ y confeti de la familia.
        EstadoMascota.EXITO -> {
            val dy = listOf(0, -2, -3, -2, 0, 1)[f]
            cuerpo(dy = dy, ojos = "fiesta", brazoI = 5, brazoD = 5, pies = f)
            rect(25, 2, 6, 6, MENTA); put(25, 2, Color.Transparent); put(30, 2, Color.Transparent)
            put(25, 7, Color.Transparent); put(30, 7, Color.Transparent)
            put(26, 4, OJO); put(27, 5, OJO); put(28, 4, OJO); put(29, 3, OJO)
            val colores = listOf(PICO, MENTA, MEJ, VIOLETA, BLANCO)
            listOf(3 to 2, 8 to 5, 14 to 1, 5 to 11, 2 to 18, 22 to 12).forEachIndexed { k, (x, y0) ->
                put(x + (if ((f + k) % 2 == 0) 0 else 1), (y0 + f * 2 + k) % 20, colores[k % colores.size])
            }
        }
        // Algo falló: antena caída, cara de preocupación, tiembla y parpadea un aviso coral.
        EstadoMascota.ERROR -> {
            cuerpo(dx = listOf(0, -1, 0, 1)[f], dy = 1, ojos = "preocupado", brazoI = -1, brazoD = -1, antena = 1)
            if (f != 2) {
                rect(26, 9, 5, 7, CORAL); put(26, 9, Color.Transparent); put(30, 9, Color.Transparent)
                put(26, 15, Color.Transparent); put(30, 15, Color.Transparent)
                rect(28, 10, 1, 3, OJO); put(28, 14, OJO)
            }
        }
        // Nada todavía: mira a un lado y a otro junto a una caja vacía de línea discontinua.
        EstadoMascota.VACIO -> {
            val ojos = when (f) { 0, 1, 2 -> "mira_der"; 4, 5, 6 -> "mira_izq"; else -> "normal" }
            cuerpo(dx = if (ojos == "mira_izq") -4 else -3, ojos = ojos, pies = if (f == 3 || f == 7) 1 else 0)
            for (i in 0 until 7) for (j in 0 until 7) {
                val borde = i == 0 || j == 0 || i == 6 || j == 6
                if (borde && (i + j) % 2 == 0) put(23 + i, 18 + j, METAL)
            }
            // Un «?» violeta asoma sobre la caja.
            if (f in 3..6) { val y = if (f % 2 == 0) 10 else 11; rect(25, y, 3, 1, VIOLETA); put(27, y + 1, VIOLETA); put(26, y + 2, VIOLETA); put(26, y + 4, VIOLETA) }
        }
    }
    // Quita los píxeles marcados como transparentes (esquinas redondeadas de los sellos).
    px.entries.removeAll { it.value == Color.Transparent }
    return px
}
