package org.arviko.connect.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota
import kotlin.random.Random

internal val FRASES_ARVIKO = listOf(
    "¡Asere, qué volá!", "¡Dale, que tú puedes!", "¡Qué bueno verte!", "Aquí estoy, pendiente de tu línea",
    "¡Pa'lante!", "¿Todo bien por ahí?", "¡Tremendo día para conectarse!", "Mi antena capta buena vibra",
    "¡Cuida tus datos, mi socio!", "Sin apuro, que yo espero", "¡Qué rico que viniste!", "Soy ARVIKO, tu ayudante",
    "¡Wepa!", "Tu saldo y yo, a buen recaudo", "¿Una vueltecita por Nauta?", "¡Vamos a ver qué hay hoy!",
    "¡Estoy cargadito de energía!", "¡Ey, que me despeinas la antena!", "¡Me encanta ayudarte!", "¡Un saludo pa' la familia!",
)
internal const val FRASE_COSQUILLAS = "¡Me haces cosquillas!"
internal val REACCIONES = listOf(EstadoMascota.SALTO, EstadoMascota.RIE, EstadoMascota.GUINO, EstadoMascota.SORPRENDIDO)
internal const val ESPERA_ENTRE_REACCIONES_MS = 1_000L
internal const val TOQUES_COSQUILLAS = 5
private const val SEGUIDOS_MS = 2_000L
private const val DURA_GLOBO_MS = 2_000L

internal fun <T> otraDistinta(lista: List<T>, anterior: T?, azar: Random = Random.Default): T =
    lista.filter { it != anterior }.ifEmpty { lista }.random(azar)

/** Lo que pasa con cada toque: null si llega antes de 1 s desde la última reacción. */
internal class ToquesArviko(private val azar: Random = Random.Default) {
    private var ultimaReaccion = -ESPERA_ENTRE_REACCIONES_MS
    private var ultimoToque = Long.MIN_VALUE / 2
    private var seguidos = 0
    private var escena: EstadoMascota? = null
    private var frase: String? = null

    fun tocar(ahoraMs: Long): Pair<EstadoMascota, String>? {
        seguidos = if (ahoraMs - ultimoToque <= SEGUIDOS_MS) seguidos + 1 else 1
        ultimoToque = ahoraMs
        if (ahoraMs - ultimaReaccion < ESPERA_ENTRE_REACCIONES_MS) return null
        ultimaReaccion = ahoraMs
        if (seguidos >= TOQUES_COSQUILLAS) { seguidos = 0; escena = EstadoMascota.RIE; frase = FRASE_COSQUILLAS; return EstadoMascota.RIE to FRASE_COSQUILLAS }
        val e = otraDistinta(REACCIONES, escena, azar).also { escena = it }
        val f = otraDistinta(FRASES_ARVIKO, frase, azar).also { frase = it }
        return e to f
    }
}

/**
 * ARVIKO que reacciona al tocarlo (saltito, risa, guiño o sorpresa) con una frase en un globo. Tocarlo
 * nunca consulta nada ni cambia de pantalla. Con [reaccionar] en false (un «momento» manda) solo se ve.
 */
@Composable
fun ArvikoTocable(base: EstadoMascota, tamano: Dp, modifier: Modifier = Modifier, reaccionar: Boolean = true) {
    val toques = remember { ToquesArviko() }
    var escena by remember { mutableStateOf<EstadoMascota?>(null) }
    var frase by remember { mutableStateOf<String?>(null) }
    var vez by remember { mutableIntStateOf(0) }
    LaunchedEffect(vez) {
        if (vez == 0) return@LaunchedEffect
        delay(DURA_GLOBO_MS)
        escena = null; frase = null
    }
    val tocable = if (reaccionar) Modifier.clickable(interactionSource = null, indication = null, role = Role.Button,
        onClickLabel = "Saludar a ARVIKO") {
        toques.tocar(SystemClock.uptimeMillis())?.let { (e, f) -> escena = e; frase = f; vez++ }
    } else Modifier
    Box(modifier.then(tocable)) {
        Mascota(if (reaccionar) escena ?: base else base, tamano = tamano)
        val texto = frase
        if (reaccionar && texto != null) {
            val alto = with(LocalDensity.current) { 44.dp.roundToPx() }
            Popup(alignment = Alignment.TopEnd, offset = IntOffset(0, -alto), properties = PopupProperties(focusable = false)) {
                Text(texto, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.widthIn(max = 220.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp, 14.dp, 2.dp, 14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}

/** Saludo del Inicio al abrir o volver: sueño por la mañana temprano, despierto de día y dormido de noche. */
internal fun escenaDeHora(hora: Int, azar: Random = Random.Default): EstadoMascota = when (hora) {
    in 5..8 -> EstadoMascota.SUENO
    in 9..20 -> if (azar.nextBoolean()) EstadoMascota.ALEGRE else EstadoMascota.GUINO
    else -> EstadoMascota.DORMIDO
}
