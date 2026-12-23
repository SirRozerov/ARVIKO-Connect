package org.arviko.connect.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.arviko.connect.core.designsystem.sinAnimaciones

/*
 * Animaciones de la app. Todas pasan por graphicsLayer (no vuelven a medir ni a componer la
 * pantalla), duran poco y se apagan del todo con «Reducir animaciones» o sin animaciones en Android:
 * así no pesan en teléfonos de gama baja.
 */

/**
 * La tarjeta aparece subiendo un poco y haciéndose visible, una detrás de otra según [indice].
 * Solo la primera vez que se ve la pantalla: al volver a la pestaña ya está en su sitio.
 */
@Composable
fun Modifier.aparecer(indice: Int): Modifier {
    if (sinAnimaciones()) return this
    var hecho by rememberSaveable { mutableStateOf(false) }
    val avance = remember { Animatable(if (hecho) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (hecho) return@LaunchedEffect
        delay(40L * indice.coerceIn(0, 7))
        avance.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        hecho = true
    }
    return graphicsLayer {
        alpha = avance.value
        translationY = (1f - avance.value) * 24f * density
    }
}

/** Como [aparecer], pero vuelve a empezar cada vez que [visible] pasa a true (p. ej. al abrir el menú). */
@Composable
fun Modifier.aparecerCuando(visible: Boolean, indice: Int): Modifier {
    if (sinAnimaciones()) return this
    val avance = remember { Animatable(1f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        avance.snapTo(0f)
        delay(35L * indice.coerceIn(0, 12))
        avance.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
    }
    return graphicsLayer { alpha = avance.value; translationX = (1f - avance.value) * -16f * density }
}

internal const val ESCALA_PULSADO = 0.94f

/** Al pulsar, el botón se hunde un poquito, vuelve con un rebote suave y da un toque ligero al soltar. */
@Composable
fun Modifier.rebote(interaccion: InteractionSource): Modifier {
    val vista = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(interaccion) {
        interaccion.interactions.collect { if (it is androidx.compose.foundation.interaction.PressInteraction.Release) vibrarToque(vista) }
    }
    if (sinAnimaciones()) return this
    val pulsado by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(if (pulsado) ESCALA_PULSADO else 1f, spring(dampingRatio = 0.5f, stiffness = 900f), label = "rebote")
    return graphicsLayer { scaleX = escala; scaleY = escala }
}

/**
 * Lo mismo que [rebote] para botones y tarjetas que no exponen su InteractionSource. Escucha el dedo en
 * la pasada Initial sin consumir nada (el clic sigue siendo del botón) y mira en la Final si una lista
 * se llevó el gesto: así arrastrar para desplazar no hunde ni vibra.
 */
@Composable
fun Modifier.pulsable(activo: Boolean = true): Modifier {
    if (!activo) return this
    val vista = androidx.compose.ui.platform.LocalView.current
    val quieta = sinAnimaciones()
    var pulsado by remember { mutableStateOf(false) }
    val escala by animateFloatAsState(if (pulsado && !quieta) ESCALA_PULSADO else 1f, spring(dampingRatio = 0.5f, stiffness = 900f), label = "pulsable")
    return this.then(if (quieta) Modifier else Modifier.graphicsLayer { scaleX = escala; scaleY = escala })
        .pointerInput(Unit) {
            awaitEachGesture {
                val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pulsado = true
                var valido = true
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Final)
                    val c = ev.changes.firstOrNull { it.id == abajo.id } ?: break
                    if (c.changedToUpIgnoreConsumed()) { if (valido && !c.isOutOfBounds(size, extendedTouchPadding)) vibrarToque(vista); break }
                    if ((c.isConsumed && c.positionChangeIgnoreConsumed() != androidx.compose.ui.geometry.Offset.Zero) || c.isOutOfBounds(size, extendedTouchPadding)) {
                        valido = false; pulsado = false
                    }
                }
                pulsado = false
            }
        }
}

/** «245,50» → 245.5. Null si el texto no es una cantidad. */
fun cantidad(texto: String): Double? = texto.replace(".", "").replace(',', '.').toDoubleOrNull()

/** 245.5 → «245,50». */
fun cantidadTexto(v: Double): String = "%.2f".format(java.util.Locale.ROOT, v).replace('.', ',')

/** «1,5 GB» → 1,5 y « GB»; «245,50» → 245,5 y «». Null si hay más de una cifra (p. ej. «44 h 52 min»). */
internal fun partirCifra(texto: String): Pair<Double, String>? {
    val m = Regex("^([0-9][0-9.]*(?:,[0-9]+)?)(\\D*)$").find(texto.trim()) ?: return null
    return cantidad(m.groupValues[1])?.let { it to m.groupValues[2] }
}

/** Con los mismos decimales que traía el texto: «1,5 GB» no pasa a «1,50 GB» mientras cuenta. */
internal fun cifraConDecimales(v: Double, decimales: Int): String =
    if (decimales == 0) Math.round(v).toString() else "%.${decimales}f".format(java.util.Locale.ROOT, v).replace('.', ',')

private fun decimalesDe(texto: String) = texto.trim().substringBefore(' ').substringAfter(',', "").takeWhile(Char::isDigit).length

/**
 * Cifra que cuenta desde lo que enseñaba antes hasta el valor nuevo (la primera vez, desde 0). Si sube,
 * brilla en cian un momento. Lectores de pantalla oyen siempre el valor final, no los intermedios.
 */
@Composable
fun CifraAnimada(texto: String, estilo: TextStyle, peso: FontWeight? = null, modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE, overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip) {
    val partes = partirCifra(texto)
    var anterior by rememberSaveable { mutableStateOf<String?>(null) }
    if (partes == null || sinAnimaciones()) {
        SideEffect { anterior = texto }
        Text(texto, style = estilo, fontWeight = peso, modifier = modifier, maxLines = maxLines, overflow = overflow); return
    }
    val (valor, sufijo) = partes
    val desde = remember(texto) { anterior?.let { a -> partirCifra(a)?.takeIf { it.second == sufijo }?.first } ?: if (anterior == null) 0.0 else valor }
    val avance = remember(texto) { Animatable(if (desde == valor) 1f else 0f) }
    val destello = remember(texto) { Animatable(0f) }
    LaunchedEffect(texto) {
        anterior = texto
        if (anterior != null && desde < valor && desde != 0.0) launch { destello.animateTo(1f, tween(150)); destello.animateTo(0f, tween(450)) }
        avance.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val dec = decimalesDe(texto)
    val base = estilo.color
    Text(cifraConDecimales(desde + (valor - desde) * avance.value, dec) + sufijo, style = estilo, fontWeight = peso,
        color = if (destello.value > 0f) androidx.compose.ui.graphics.lerp(base, org.arviko.connect.core.designsystem.Marca.Cian, destello.value) else base,
        maxLines = maxLines, overflow = overflow,
        modifier = modifier.semantics { contentDescription = texto })
}

/** Palomita que se dibuja de un trazo (0,4 s) en azul y cian. Con «Reducir animaciones», ya dibujada. */
@Composable
fun PalomitaDibujada(modifier: Modifier = Modifier, tamano: androidx.compose.ui.unit.Dp = 22.dp, descripcion: String? = "Hecho") {
    val quieta = sinAnimaciones()
    val trazo = remember { Animatable(if (quieta) 1f else 0f) }
    LaunchedEffect(Unit) { if (!quieta) trazo.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
    val camino = remember { androidx.compose.ui.graphics.Path() }
    val medida = remember { androidx.compose.ui.graphics.PathMeasure() }
    val parcial = remember { androidx.compose.ui.graphics.Path() }
    androidx.compose.foundation.Canvas(modifier.size(tamano).then(if (descripcion != null) Modifier.semantics { contentDescription = descripcion } else Modifier)) {
        val w = size.width
        camino.reset()
        camino.moveTo(w * 0.18f, w * 0.54f); camino.lineTo(w * 0.42f, w * 0.76f); camino.lineTo(w * 0.84f, w * 0.28f)
        medida.setPath(camino, false)
        parcial.reset()
        medida.getSegment(0f, medida.length * trazo.value, parcial, true)
        drawPath(parcial, androidx.compose.ui.graphics.Brush.linearGradient(listOf(org.arviko.connect.core.designsystem.Marca.Azul,
            org.arviko.connect.core.designsystem.Marca.Cian)),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.13f, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** Un brillo que cruza una vez la superficie (0,6 s). Solo dibuja: no recompone la tarjeta. */
@Composable
fun Modifier.brilloQueCruza(activo: Boolean): Modifier {
    if (!activo || sinAnimaciones()) return this
    val paso = remember { Animatable(0f) }
    LaunchedEffect(Unit) { paso.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
    return drawWithContent {
        drawContent()
        val v = paso.value
        if (v <= 0f || v >= 1f) return@drawWithContent
        val ancho = size.width * 0.35f
        val x = -ancho + (size.width + ancho * 2) * v
        drawRect(androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f),
                androidx.compose.ui.graphics.Color.Transparent),
            start = androidx.compose.ui.geometry.Offset(x - ancho, 0f), end = androidx.compose.ui.geometry.Offset(x + ancho, size.height)))
    }
}

enum class EstadoEspera { REPOSO, ESPERANDO, HECHO }

/**
 * Botón de una acción con espera: se encoge a un círculo con la rueda de carga y, si sale bien, enseña la
 * palomita. Al volver a REPOSO recupera su texto. El ancho se anima solo durante el cambio.
 */
@Composable
fun BotonConEspera(estado: EstadoEspera, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: androidx.compose.material3.ButtonColors = androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = AZUL_BOTON, contentColor = androidx.compose.ui.graphics.Color.White,
        disabledContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest,
        disabledContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant),
    alto: androidx.compose.ui.unit.Dp = 48.dp,
    descripcionEspera: String = "Un momento…", cristalColor: androidx.compose.ui.graphics.Color? = null, contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val quieta = sinAnimaciones()
    val circulo = estado != EstadoEspera.REPOSO
    val fraccion by animateFloatAsState(if (circulo) 0f else 1f, if (quieta) androidx.compose.animation.core.snap() else tween(260, easing = FastOutSlowInEasing), label = "espera")
    androidx.compose.foundation.layout.BoxWithConstraints(modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
        val lleno = maxWidth.takeIf { it != androidx.compose.ui.unit.Dp.Infinity } ?: 240.dp
        val ancho = 48.dp + (lleno - 48.dp) * fraccion
        val forma = androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.lerp(24.dp, 12.dp, fraccion))
        // En espera el botón sigue con su color (no el gris de apagado): solo deja de aceptar toques.
        val deCristal = cristalColor != null && (enabled || circulo) && cristalActivo()
        androidx.compose.material3.Button(onClick = { if (!circulo) onClick() }, enabled = enabled || circulo,
            colors = if (deCristal) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = androidx.compose.ui.graphics.Color.White) else colors,
            shape = forma,
            contentPadding = if (fraccion < 0.6f) androidx.compose.foundation.layout.PaddingValues(0.dp) else androidx.compose.material3.ButtonDefaults.ContentPadding,
            modifier = Modifier.width(ancho).heightIn(min = alto).pulsable(enabled && !circulo)
                .then(if (deCristal && cristalColor != null) Modifier.cristalDeColor(forma, listOf(cristalColor)) else Modifier)
                .then(if (estado == EstadoEspera.ESPERANDO) Modifier.semantics { contentDescription = descripcionEspera } else Modifier)) {
            when {
                estado == EstadoEspera.HECHO -> PalomitaDibujada(tamano = 24.dp)
                estado == EstadoEspera.ESPERANDO -> androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp,
                    color = androidx.compose.material3.LocalContentColor.current)
                fraccion > 0.6f -> contenido()
            }
        }
    }
}
