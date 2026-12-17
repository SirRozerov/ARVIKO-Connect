package org.arviko.connect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.arviko.connect.core.designsystem.Marca
import org.arviko.connect.core.designsystem.sinAnimaciones

private val COLORES_CONFETI = listOf(Color(0xFF1BFBFD), Color(0xFF5EF0E6), Color(0xFFFF8CAA), Marca.AzulClaro, Color.White, Marca.Oro)

/** Una pieza de confeti: de dónde sale (0..1 del ancho), cuánto se desvía, su velocidad y color. */
internal data class Pieza(val x: Float, val deriva: Float, val velocidad: Float, val color: Int, val retraso: Float)

internal fun piezasConfeti(n: Int = 28, semilla: Int = 7): List<Pieza> {
    val r = java.util.Random(semilla.toLong())
    return List(n) { Pieza(r.nextFloat(), (r.nextFloat() - 0.5f) * 0.3f, 0.7f + r.nextFloat() * 0.6f, it % COLORES_CONFETI.size, r.nextFloat() * 0.25f) }
}

/**
 * Lluvia corta de cuadraditos pixel cuando [disparo] cambia (y no es 0). Dura 1,6 s y se para.
 * El tiempo se lee solo al dibujar: cada cuadro repinta el lienzo, no recompone la pantalla.
 */
@Composable
fun ConfetiPixel(disparo: Int, modifier: Modifier = Modifier) {
    if (disparo == 0 || sinAnimaciones()) return
    val t = remember { mutableFloatStateOf(-1f) }
    val piezas = remember(disparo) { piezasConfeti(semilla = disparo) }
    LaunchedEffect(disparo) {
        val inicio = withFrameNanos { it }
        var ahora = inicio
        while (ahora - inicio < 1_600_000_000L) {
            ahora = withFrameNanos { it }
            t.floatValue = (ahora - inicio) / 1_600_000_000f
        }
        t.floatValue = -1f
    }
    Canvas(modifier.fillMaxSize()) {
        val v = t.floatValue
        if (v < 0f) return@Canvas
        val lado = 4.dp.toPx()
        for (p in piezas) {
            val k = ((v - p.retraso) / (1f - p.retraso)).coerceIn(0f, 1f)
            if (k <= 0f) continue
            val y = -lado + k * k * p.velocidad * (size.height + lado * 2)
            val x = (p.x + p.deriva * k) * size.width
            val alfa = if (k > 0.8f) (1f - k) / 0.2f else 1f
            drawRect(COLORES_CONFETI[p.color].copy(alpha = alfa), Offset(x, y), Size(lado, lado))
        }
    }
}

/** Destellos pixel muy suaves sobre la tarjeta del saldo: cinco puntos que se encienden por turnos. */
@Composable
fun DestellosPixel(modifier: Modifier = Modifier) {
    if (sinAnimaciones()) return
    val turno = remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(900); withFrameNanos { }; turno.intValue++ }
    }
    val puntos = remember { listOf(0.62f to 0.12f, 0.78f to 0.30f, 0.90f to 0.08f, 0.70f to 0.55f, 0.95f to 0.45f) }
    Canvas(modifier.fillMaxSize()) {
        val lado = 3.dp.toPx()
        puntos.forEachIndexed { i, (px, py) ->
            val fase = (turno.intValue + i * 2) % 5
            val alfa = when (fase) { 0 -> 0.55f; 1 -> 0.3f; else -> 0.08f }
            val c = Offset(px * size.width, py * size.height)
            drawRect(Color.White.copy(alpha = alfa), c, Size(lado, lado))
            if (fase == 0) {
                drawRect(Color.White.copy(alpha = 0.25f), c + Offset(-lado, 0f), Size(lado, lado))
                drawRect(Color.White.copy(alpha = 0.25f), c + Offset(lado, 0f), Size(lado, lado))
                drawRect(Color.White.copy(alpha = 0.25f), c + Offset(0f, -lado), Size(lado, lado))
                drawRect(Color.White.copy(alpha = 0.25f), c + Offset(0f, lado), Size(lado, lado))
            }
        }
    }
}

/** ARVIKO entra cayendo desde arriba con un rebote (bienvenida); quieto si la app va sin animaciones. */
@Composable
fun MascotaEntrada(estado: org.arviko.connect.core.designsystem.EstadoMascota, tamano: androidx.compose.ui.unit.Dp,
    dibujo: @Composable (org.arviko.connect.core.designsystem.EstadoMascota) -> Unit = { org.arviko.connect.core.designsystem.Mascota(it, tamano = tamano) }) {
    val quieta = sinAnimaciones()
    val caida = remember { androidx.compose.animation.core.Animatable(if (quieta) 0f else -1f) }
    LaunchedEffect(Unit) {
        if (!quieta) caida.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = androidx.compose.animation.core.Spring.StiffnessLow))
    }
    // El valor se lee dentro de graphicsLayer: la caída mueve la capa sin recomponer.
    androidx.compose.foundation.layout.Box(Modifier.graphicsLayer {
        translationY = caida.value * 60.dp.toPx(); alpha = (1f + caida.value).coerceIn(0f, 1f)
    }) {
        dibujo(estado)
    }
}

private val ESTRELLAS = listOf(0.08f to 0.10f, 0.22f to 0.55f, 0.36f to 0.18f, 0.52f to 0.72f, 0.64f to 0.30f,
    0.80f to 0.62f, 0.92f to 0.14f, 0.15f to 0.85f, 0.72f to 0.92f, 0.45f to 0.40f)

/** Estrellas pixel cian en la franja de arriba del negro puro: la «órbita» de ARVIKO. Solo redibuja, no recompone. */
@Composable
fun Modifier.estrellasArviko(): Modifier {
    val quieta = sinAnimaciones()
    val turno = remember { mutableIntStateOf(0) }
    if (!quieta) LaunchedEffect(Unit) { while (true) { delay(1100); turno.intValue++ } }
    return drawBehind {
        val lado = 2.dp.toPx()
        val alto = minOf(size.height, 300.dp.toPx())
        ESTRELLAS.forEachIndexed { i, (px, py) ->
            val fase = if (quieta) 1 else (turno.intValue + i * 3) % 7
            val alfa = when (fase) { 0 -> 0.75f; 1 -> 0.4f; else -> 0.18f }
            val c = Offset(px * size.width, py * alto)
            drawRect(Marca.Cian.copy(alpha = alfa), c, Size(lado, lado))
            if (fase == 0) {
                val brillo = Marca.Cian.copy(alpha = 0.3f)
                drawRect(brillo, c + Offset(-lado, 0f), Size(lado, lado)); drawRect(brillo, c + Offset(lado, 0f), Size(lado, lado))
                drawRect(brillo, c + Offset(0f, -lado), Size(lado, lado)); drawRect(brillo, c + Offset(0f, lado), Size(lado, lado))
            }
        }
    }
}
