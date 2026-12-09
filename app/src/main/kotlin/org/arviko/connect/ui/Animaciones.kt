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
import kotlinx.coroutines.delay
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
        delay(45L * indice.coerceAtMost(8))
        avance.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        hecho = true
    }
    return graphicsLayer {
        alpha = avance.value
        translationY = (1f - avance.value) * 24f * density
    }
}

/** Al pulsar, el botón se hunde un poquito y vuelve con un rebote suave. */
@Composable
fun Modifier.rebote(interaccion: InteractionSource): Modifier {
    if (sinAnimaciones()) return this
    val pulsado by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(if (pulsado) 0.96f else 1f, spring(dampingRatio = 0.5f, stiffness = 900f), label = "rebote")
    return graphicsLayer { scaleX = escala; scaleY = escala }
}

/** «245,50» → 245.5. Null si el texto no es una cantidad. */
fun cantidad(texto: String): Double? = texto.replace(".", "").replace(',', '.').toDoubleOrNull()

/** 245.5 → «245,50». */
fun cantidadTexto(v: Double): String = "%.2f".format(java.util.Locale.ROOT, v).replace('.', ',')

/**
 * Cifra que cuenta desde 0 hasta su valor (0,7 s) la primera vez que se ve. Lectores de pantalla
 * oyen siempre el valor final, no los números intermedios.
 */
@Composable
fun CifraAnimada(texto: String, estilo: TextStyle, peso: FontWeight? = null) {
    val valor = cantidad(texto)
    if (valor == null || sinAnimaciones()) { Text(texto, style = estilo, fontWeight = peso); return }
    var hecho by rememberSaveable(texto) { mutableStateOf(false) }
    val avance = remember(texto) { Animatable(if (hecho) 1f else 0f) }
    LaunchedEffect(texto) {
        if (!hecho) { avance.animateTo(1f, tween(700, easing = FastOutSlowInEasing)); hecho = true }
    }
    Text(cantidadTexto(valor * avance.value), style = estilo, fontWeight = peso,
        modifier = Modifier.semantics { contentDescription = texto })
}
