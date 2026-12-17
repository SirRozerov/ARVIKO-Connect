package org.arviko.connect.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * ARVIKO en Connect: el mismo personaje pixel-art de la familia (rejilla de 32×32, lado sombreado en
 * «falso 3D», pico de estrella del logo), dibujado con rectángulos, sin imágenes. El cuerpo es el de
 * ARVIKO Shop; lo propio de Connect es la antena con su bolita azul y estas escenas.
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
    TRISTE("ARVIKO está triste: te queda poco saldo", 6, 380, 3),
    ALEGRE("ARVIKO está alegre: vas bien de saldo", 6, 200, 3),
    SORPRENDIDO("ARVIKO se sorprende: ¡cuánto saldo!", 6, 180, 2),
    DORMIDO("ARVIKO duerme: toca para consultar tu saldo", 6, 600, 0),
    CONECTANDO("ARVIKO conecta con Nauta", 4, 260, 0),
    CONECTADO("ARVIKO navega: estás conectado a Nauta", 6, 320, 3),
    CELEBRA("ARVIKO celebra con confeti", 8, 120, 3),
    GUINO("ARVIKO te guiña un ojo", 6, 260, 2),
    RIE("ARVIKO se ríe", 4, 160, 2),
    SUENO("ARVIKO tiene sueño y bosteza", 6, 350, 1),
    SALTO("ARVIKO da un saltito", 6, 110, 1),
}

/**
 * Trajes de ARVIKO: se desbloquean con logros y se ven en toda la app y en el widget. Los [deFecha] no se
 * eligen: ARVIKO se los pone solo en su fecha y luego vuelve al traje elegido.
 */
enum class Traje(val nombre: String, val deFecha: Boolean = false) {
    NORMAL("Clásico"),
    GORRA("Gorra roja"),
    ANTENA_ORO("Antena dorada"),
    GAFAS("Gafas de sol"),
    PAJARITA("Pajarita"),
    ANTENA_MENTA("Antena Wi-Fi"),
    CORONA("Corona"),
    GORRO_FIESTA("Gorro de fiesta"),
    AURICULARES("Auriculares"),
    BUFANDA("Bufanda"),
    GORRO_NAVIDAD("Gorro de Navidad", deFecha = true),
    CORAZON("Corazón", deFecha = true),
    FLOR("Flor", deFecha = true),
    CORBATA("Corbata", deFecha = true),
}

val LocalTraje = androidx.compose.runtime.compositionLocalOf { Traje.NORMAL }

private val ROJO = Color(0xFFE8384F); private val ROJO_OSCURO = Color(0xFFA81E33); private val ROSA = Color(0xFFFF4F8B)
private val CUERPO = Color(0xFF2496FF); private val SOMBRA = Color(0xFF105CC8); private val LUZ = Color(0xFF78C8FF)
private val PICO = Color(0xFF1BFBFD); private val OJO = Color(0xFF01020B); private val MEJ = Color(0xFFFF8CAA)
private val BLANCO = Color(0xFFEBF0FF); private val LADO = Color(0xFF0E46AA); private val LADO2 = Color(0xFF093080)
private val METAL = Color(0xFFC8D2E6)
private val AZUL_CLARO = Marca.AzulClaro; private val CIAN = Marca.Cian; private val ORO = Marca.Oro

@Composable
fun Mascota(estado: EstadoMascota, modifier: Modifier = Modifier, tamano: Dp = 96.dp, traje: Traje = LocalTraje.current) {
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
    // Al cambiar de emoción, un saltito corto (el primer estado aparece sin él).
    val salto = remember { Animatable(1f) }
    var anterior by remember { mutableStateOf(estado) }
    LaunchedEffect(estado) {
        if (estado == anterior) return@LaunchedEffect
        anterior = estado
        if (!quieta) { salto.snapTo(0.75f); salto.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
    }
    // Cada fotograma se pinta una vez en 32×32 y luego solo se amplía sin suavizar (píxeles nítidos).
    val imagen = remember(estado, f, traje) { fotograma(estado, f, traje) }
    Canvas(modifier.size(tamano).graphicsLayer { scaleX = salto.value; scaleY = salto.value }
        .semantics { contentDescription = estado.descripcion }) {
        drawImage(imagen, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None)
    }
}

/** Fotogramas ya dibujados (unos 4 KB cada uno): se guardan solo los que se van usando. */
private val fotogramas = HashMap<Triple<EstadoMascota, Int, Traje>, ImageBitmap>()

fun fotograma(estado: EstadoMascota, f: Int, traje: Traje = Traje.NORMAL): ImageBitmap = synchronized(fotogramas) {
    fotogramas.getOrPut(Triple(estado, f, traje)) {
        val px = pixeles(estado, f, traje)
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
internal fun pixeles(e: EstadoMascota, f: Int, traje: Traje = Traje.NORMAL): Map<Long, Color> {
    val px = LinkedHashMap<Long, Color>()
    fun put(x: Int, y: Int, c: Color) { if (x in 0..31 && y in 0..31) px[x.toLong() shl 32 or (y.toLong() and 0xffffffff)] = c }
    fun rect(x: Int, y: Int, w: Int, h: Int, c: Color) { for (i in 0 until w) for (j in 0 until h) put(x + i, y + j, c) }

    /** El cuerpo de ARVIKO (mismo dibujo que en Shop) más la antena de Connect. */
    fun cuerpo(dx: Int = 0, dy: Int = 0, ojos: String = "normal", brazoI: Int = 0, brazoD: Int = 0, pies: Int = 0, antena: Int = 0) {
        val x0 = 9 + dx; val y0 = 10 + dy
        val alto = 12
        // Antena (sello de Connect): sale del lado derecho de la cabeza; 0 tiesa, 1 caída.
        val ax = x0 + 12; val ay = y0 - 1
        val bola = when (traje) { Traje.ANTENA_ORO -> ORO; Traje.ANTENA_MENTA -> CIAN; else -> AZUL_CLARO }
        if (antena == 0) { rect(ax, ay - 3, 1, 3, LADO); rect(ax - 1, ay - 6, 3, 3, bola); put(ax - 1, ay - 6, BLANCO) }
        else { put(ax, ay - 1, LADO); put(ax + 1, ay - 2, LADO); put(ax + 2, ay - 2, LADO); rect(ax + 3, ay - 3, 3, 3, bola); put(ax + 3, ay - 3, BLANCO) }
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
            "triste" -> {
                rect(ex, ey + 1, 2, 2, OJO); rect(ex + 6, ey + 1, 2, 2, OJO)
                put(ex, ey - 1, OJO); put(ex + 1, ey - 2, OJO); put(ex + 7, ey - 2, OJO); put(ex + 8, ey - 1, OJO)
                put(ex + 3, ey + 5, OJO); put(ex + 4, ey + 4, OJO); put(ex + 5, ey + 4, OJO); put(ex + 6, ey + 5, OJO)
            }
            "alegre" -> {
                for (o in listOf(ex, ex + 6)) { put(o, ey + 1, OJO); put(o + 1, ey, OJO); put(o + 2, ey + 1, OJO) }
                put(ex + 3, ey + 3, OJO); put(ex + 4, ey + 4, OJO); put(ex + 5, ey + 4, OJO); put(ex + 6, ey + 3, OJO)
            }
            "sorprendido" -> {
                rect(ex - 1, ey - 1, 3, 3, OJO); rect(ex + 6, ey - 1, 3, 3, OJO); put(ex - 1, ey - 1, BLANCO); put(ex + 6, ey - 1, BLANCO)
                rect(ex + 3, ey + 3, 3, 3, OJO); put(ex + 4, ey + 4, MEJ)
            }
            "risa" -> {
                for (o in listOf(ex, ex + 6)) { put(o, ey + 1, OJO); put(o + 1, ey, OJO); put(o + 2, ey + 1, OJO) }
                rect(ex + 2, ey + 3, 5, 3, OJO); rect(ex + 3, ey + 5, 3, 1, MEJ)
            }
            "sueno" -> {
                rect(ex, ey + 1, 2, 1, OJO); rect(ex + 6, ey + 1, 2, 1, OJO)
                put(ex, ey, LADO); put(ex + 1, ey, LADO); put(ex + 6, ey, LADO); put(ex + 7, ey, LADO)
            }
            "bostezo" -> {
                rect(ex, ey + 1, 3, 1, OJO); rect(ex + 6, ey + 1, 3, 1, OJO)
                rect(ex + 3, ey + 3, 3, 4, OJO); rect(ex + 4, ey + 5, 1, 1, MEJ)
            }
            "guino" -> {
                rect(ex, ey, 2, 2, OJO); rect(ex + 6, ey + 1, 3, 1, OJO)
                put(ex + 3, ey + 3, OJO); put(ex + 4, ey + 4, OJO); put(ex + 5, ey + 4, OJO); put(ex + 6, ey + 3, OJO)
            }
            else -> { rect(ex, ey, 2, 2, OJO); rect(ex + 6, ey, 2, 2, OJO) }
        }
        put(ex - 1, ey + 3, MEJ); put(ex + 9, ey + 3, MEJ)
        when (traje) {
            Traje.GORRA -> { rect(x0 + 1, y0 - 2, 6, 2, ROJO); rect(x0, y0, 8, 1, ROJO_OSCURO); rect(x0 - 3, y0, 3, 1, ROJO); put(x0 + 3, y0 - 2, BLANCO) }
            Traje.GAFAS -> {
                rect(ex - 1, ey - 1, 4, 3, OJO); rect(ex + 5, ey - 1, 4, 3, OJO); rect(ex + 3, ey, 2, 1, OJO)
                put(ex, ey - 1, LUZ); put(ex + 6, ey - 1, LUZ)
            }
            Traje.PAJARITA -> { rect(x0 + 4, y0 + 9, 2, 3, ROSA); rect(x0 + 8, y0 + 9, 2, 3, ROSA); rect(x0 + 6, y0 + 10, 2, 1, ROJO_OSCURO) }
            Traje.CORONA -> {
                rect(x0 + 1, y0 - 2, 6, 2, ORO); put(x0 + 1, y0 - 3, ORO); put(x0 + 3, y0 - 3, ORO); put(x0 + 6, y0 - 3, ORO)
                put(x0 + 3, y0 - 1, MEJ)
            }
            Traje.GORRO_FIESTA -> {
                rect(x0 + 1, y0 - 1, 7, 1, CIAN); rect(x0 + 2, y0 - 2, 5, 1, ROSA); rect(x0 + 2, y0 - 3, 5, 1, CIAN)
                rect(x0 + 3, y0 - 4, 3, 1, ROSA); rect(x0 + 3, y0 - 5, 3, 1, CIAN); put(x0 + 4, y0 - 6, ROSA)
                rect(x0 + 3, y0 - 8, 3, 2, BLANCO); put(x0 + 4, y0 - 2, ORO); put(x0 + 3, y0 - 4, ORO)
            }
            Traje.AURICULARES -> {
                rect(x0, y0 - 2, 12, 1, OJO); rect(x0 - 1, y0 - 1, 1, 3, OJO); rect(x0 + 12, y0 - 1, 1, 3, OJO)
                rect(x0 - 2, y0 + 1, 3, 5, ROSA); rect(x0 + 11, y0 + 1, 3, 5, ROSA); put(x0 - 2, y0 + 1, BLANCO); put(x0 + 13, y0 + 1, BLANCO)
            }
            Traje.GORRO_NAVIDAD -> {
                rect(x0, y0 - 1, 9, 1, BLANCO); rect(x0 + 1, y0 - 3, 7, 2, ROJO); rect(x0 + 2, y0 - 5, 5, 2, ROJO)
                rect(x0 + 4, y0 - 6, 3, 1, ROJO); put(x0 + 7, y0 - 6, ROJO_OSCURO); put(x0 + 8, y0 - 6, ROJO_OSCURO)
                rect(x0 + 9, y0 - 8, 2, 2, BLANCO); put(x0 + 2, y0 - 3, ROJO_OSCURO); put(x0 + 3, y0 - 5, ROJO_OSCURO)
            }
            Traje.CORAZON -> {
                val hx = x0 - 5; val hy = y0 - 8
                put(hx + 1, hy, ROSA); put(hx + 3, hy, ROSA)
                rect(hx, hy + 1, 5, 1, ROSA); rect(hx + 1, hy + 2, 3, 1, ROSA); put(hx + 2, hy + 3, ROSA)
                put(hx + 1, hy + 1, BLANCO); put(hx + 4, hy + 1, ROJO_OSCURO)
            }
            Traje.FLOR -> {
                val fx = x0 + 2; val fy = y0 - 3
                put(fx, fy, ORO)
                put(fx - 1, fy, ROSA); put(fx + 1, fy, ROSA); put(fx, fy - 1, ROSA); put(fx, fy + 1, ROSA)
                put(fx - 1, fy - 1, MEJ); put(fx + 1, fy + 1, MEJ); put(fx + 2, fy + 2, CIAN); put(fx + 3, fy + 2, CIAN)
            }
            Traje.CORBATA -> {
                put(x0 + 5, y0 + 9, BLANCO); put(x0 + 8, y0 + 9, BLANCO)
                rect(x0 + 6, y0 + 9, 2, 1, ROJO_OSCURO); rect(x0 + 6, y0 + 10, 2, 1, ROJO); put(x0 + 6, y0 + 11, ROJO); put(x0 + 7, y0 + 11, ROJO_OSCURO)
            }
            Traje.BUFANDA -> {
                rect(x0, y0 + 9, 12, 2, ROJO); rect(x0 + 1, y0 + 10, 10, 1, ROJO_OSCURO); rect(x0 + 8, y0 + 11, 2, 3, ROJO); put(x0 + 9, y0 + 13, ROJO_OSCURO)
            }
            else -> {}
        }
    }

    when (e) {
        // Busca señal: mira hacia la antena, se balancea un poco y las barras de cobertura se llenan una a una.
        EstadoMascota.CARGANDO -> {
            cuerpo(dx = -3, dy = if (f % 3 == 1) -1 else 0, ojos = if (f == 5) "cerrados" else "arriba", brazoD = 1)
            for (k in 0 until 4) {
                val alto = 2 + k * 2
                rect(23 + k * 2, 26 - alto, 1, alto, if (k <= f.coerceAtMost(3)) AZUL_CLARO else LADO2)
            }
            // Ondas que salen de la bolita de la antena.
            if (f % 2 == 1) { put(22, 0, PICO); put(21, 1, PICO) } else { put(23, 1, PICO); put(24, 2, PICO) }
        }
        // Todo bien: salta con los brazos arriba, sello cian con su ✓ y confeti de la familia.
        EstadoMascota.EXITO -> {
            val dy = listOf(0, -2, -3, -2, 0, 1)[f]
            cuerpo(dy = dy, ojos = "fiesta", brazoI = 5, brazoD = 5, pies = f)
            rect(25, 2, 6, 6, CIAN); put(25, 2, Color.Transparent); put(30, 2, Color.Transparent)
            put(25, 7, Color.Transparent); put(30, 7, Color.Transparent)
            put(26, 4, OJO); put(27, 5, OJO); put(28, 4, OJO); put(29, 3, OJO)
            val colores = listOf(PICO, CIAN, MEJ, AZUL_CLARO, BLANCO)
            listOf(3 to 2, 8 to 5, 14 to 1, 5 to 11, 2 to 18, 22 to 12).forEachIndexed { k, (x, y0) ->
                put(x + (if ((f + k) % 2 == 0) 0 else 1), (y0 + f * 2 + k) % 20, colores[k % colores.size])
            }
        }
        // Algo falló: antena caída, cara de preocupación, tiembla y parpadea un aviso coral.
        EstadoMascota.ERROR -> {
            cuerpo(dx = listOf(0, -1, 0, 1)[f], dy = 1, ojos = "preocupado", brazoI = -1, brazoD = -1, antena = 1)
            if (f != 2) {
                rect(26, 9, 5, 7, ORO); put(26, 9, Color.Transparent); put(30, 9, Color.Transparent)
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
            // Un «?» azul claro asoma sobre la caja.
            if (f in 3..6) { val y = if (f % 2 == 0) 10 else 11; rect(25, y, 3, 1, AZUL_CLARO); put(27, y + 1, AZUL_CLARO); put(26, y + 2, AZUL_CLARO); put(26, y + 4, AZUL_CLARO) }
        }
        // Poco saldo: se encoge, antena caída y una lágrima que baja despacio.
        EstadoMascota.TRISTE -> {
            cuerpo(dx = -2, dy = 1, ojos = "triste", brazoI = -1, brazoD = -1, antena = 1)
            val y = 17 + f % 3
            put(10, y, LUZ); if (f % 3 == 2) put(10, y + 1, LUZ)
            if (f >= 3) { rect(24, 22, 1, 2, METAL); rect(26, 23, 1, 1, METAL) }
        }
        // Saldo cómodo: da saltitos y le salen notas de música.
        EstadoMascota.ALEGRE -> {
            cuerpo(dy = listOf(0, -1, -2, -1, 0, 0)[f], ojos = "alegre", brazoI = if (f % 2 == 0) 2 else 3, brazoD = if (f % 2 == 0) 3 else 2, pies = f)
            val ny = 6 - f % 3
            rect(26, ny, 1, 4, CIAN); rect(27, ny, 2, 1, CIAN); rect(25, ny + 3, 2, 2, CIAN)
            if (f >= 2) put(3, 6 + f % 2, PICO)
        }
        // Mucho saldo: ojos enormes, da un brinco y salen destellos en cruz.
        EstadoMascota.SORPRENDIDO -> {
            cuerpo(dy = listOf(0, -3, -3, -1, 0, 0)[f], ojos = "sorprendido", brazoI = 5, brazoD = 5)
            val r = 1 + f % 3
            for ((cx, cy) in listOf(4 to 6, 27 to 8)) {
                put(cx, cy, BLANCO); for (k in 1..r) { put(cx - k, cy, PICO); put(cx + k, cy, PICO); put(cx, cy - k, PICO); put(cx, cy + k, PICO) }
            }
        }
        // Sin dato todavía: duerme respirando y las «z» suben desde la antena.
        EstadoMascota.DORMIDO -> {
            cuerpo(dx = -3, dy = if (f % 2 == 0) 1 else 0, ojos = "cerrados", antena = 1)
            for (k in 0..1) {
                val y = 10 - ((f + k * 3) % 6) * 2
                if (y >= 0) { val x = 23 + k * 4; rect(x, y, 4, 1, BLANCO); put(x + 2, y + 1, BLANCO); put(x + 1, y + 2, BLANCO); rect(x, y + 3, 4, 1, BLANCO) }
            }
        }
        // Nauta conectando: mira arriba y las ondas Wi-Fi crecen desde la antena.
        EstadoMascota.CONECTANDO -> {
            cuerpo(dx = -3, ojos = "arriba", brazoD = 2)
            val arcos = f % 4
            put(25, 9, CIAN)
            if (arcos >= 1) { put(24, 7, CIAN); put(25, 6, CIAN); put(26, 7, CIAN) }
            if (arcos >= 2) { put(23, 6, CIAN); put(24, 5, CIAN); put(25, 4, CIAN); put(26, 5, CIAN); put(27, 6, CIAN) }
            if (arcos >= 3) { put(22, 5, CIAN); put(23, 3, CIAN); put(24, 2, CIAN); put(25, 2, CIAN); put(26, 2, CIAN); put(27, 3, CIAN); put(28, 5, CIAN) }
        }
        // Conectado: contento, con el Wi-Fi lleno al lado y un punto que late.
        EstadoMascota.CONECTADO -> {
            cuerpo(dx = -3, dy = if (f == 2 || f == 3) -1 else 0, ojos = if (f == 4) "cerrados" else "alegre", brazoD = 3)
            put(25, 9, if (f % 2 == 0) CIAN else BLANCO)
            put(24, 7, CIAN); put(25, 6, CIAN); put(26, 7, CIAN)
            put(23, 6, CIAN); put(24, 5, CIAN); put(25, 4, CIAN); put(26, 5, CIAN); put(27, 6, CIAN)
            put(22, 5, CIAN); put(23, 3, CIAN); put(24, 2, CIAN); put(25, 2, CIAN); put(26, 2, CIAN); put(27, 3, CIAN); put(28, 5, CIAN)
        }
        // Recarga, compra o transferencia: gira de alegría con lluvia de confeti pixel.
        EstadoMascota.CELEBRA -> {
            cuerpo(dy = listOf(0, -2, -4, -2, 0, -2, -4, -2)[f], ojos = if (f % 4 == 3) "guino" else "fiesta", brazoI = 5, brazoD = 5, pies = f)
            val colores = listOf(PICO, CIAN, MEJ, AZUL_CLARO, BLANCO, ORO)
            // Sin tapar la cara: el confeti cae por los lados del cuerpo.
            listOf(1, 3, 27, 29, 2, 28, 4, 30, 0, 26).forEachIndexed { k, x ->
                val y = (k * 5 + f * 3) % 30
                put(x, y, colores[k % colores.size]); if (k % 3 == 0) put(x, y + 1, colores[(k + 1) % colores.size])
            }
        }
        // Ayuda: guiña un ojo y levanta un brazo, como quien dice «yo te explico».
        EstadoMascota.GUINO -> {
            cuerpo(ojos = if (f in 1..3) "guino" else "normal", brazoD = if (f in 1..3) 5 else 1)
            if (f in 1..3) { put(27, 4, PICO); put(28, 3, PICO); put(28, 5, PICO); put(29, 4, PICO) }
        }
        // Le hacen gracia: se sacude de risa con los brazos arriba y salen rayitas a los lados.
        EstadoMascota.RIE -> {
            cuerpo(dx = if (f % 2 == 0) 0 else 1, dy = if (f % 2 == 0) 0 else -1, ojos = "risa", brazoI = 4, brazoD = 4, pies = f)
            val d = f % 2
            put(2 + d, 9, PICO); put(3 + d, 8, PICO); put(2 + d, 13, PICO); put(3 + d, 14, PICO)
            put(28 - d, 8, PICO); put(29 - d, 9, PICO); put(28 - d, 14, PICO); put(29 - d, 13, PICO)
        }
        // Por la mañana: ojos pesados, se estira, bosteza y suelta una «z» pequeña.
        EstadoMascota.SUENO -> {
            val boca = f in 2..3
            cuerpo(dx = -2, dy = if (boca) -1 else 0, ojos = if (boca) "bostezo" else "sueno", brazoI = if (boca) 5 else 0, brazoD = if (boca) 5 else 0, antena = if (f < 2) 1 else 0)
            if (f >= 4) { val y = 6 - (f - 4); rect(24, y, 3, 1, BLANCO); put(25, y + 1, BLANCO); rect(24, y + 2, 3, 1, BLANCO) }
        }
        // Un saltito alegre: sube, baja y levanta polvito al caer.
        EstadoMascota.SALTO -> {
            val dy = listOf(0, -3, -5, -3, 0, 0)[f]
            cuerpo(dy = dy, ojos = if (f in 1..3) "arriba" else "normal", brazoI = if (f in 1..3) 5 else 2, brazoD = if (f in 1..3) 5 else 2, pies = if (f in 1..3) 1 else 0)
            if (f == 0 || f == 4) { put(8, 25, METAL); put(6, 26, METAL); put(23, 25, METAL); put(25, 26, METAL) }
        }
    }
    // Quita los píxeles marcados como transparentes (esquinas redondeadas de los sellos).
    px.entries.removeAll { it.value == Color.Transparent }
    return px
}
