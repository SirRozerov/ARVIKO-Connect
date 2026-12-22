package org.arviko.connect.ui

import android.os.Build
import android.view.WindowManager
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import org.arviko.connect.core.designsystem.LocalAjustesApariencia
import org.arviko.connect.core.designsystem.Marca
import org.arviko.connect.core.designsystem.esOscuro
import org.arviko.connect.core.designsystem.sinAnimaciones

/** Lo que se ve detrás de los elementos de cristal que flotan encima del contenido (barra de abajo, menú lateral). */
@Stable
class FuenteCristal(val capa: GraphicsLayer) {
    // Sin estado: solo lo lee el dibujo del cristal, que ya se repinta cuando se mueve.
    var origen: Offset = Offset.Zero
}

val LocalFuenteCristal = staticCompositionLocalOf<FuenteCristal?> { null }

@Composable
fun rememberFuenteCristal(): FuenteCristal {
    val capa = rememberGraphicsLayer()
    return remember(capa) { FuenteCristal(capa) }
}

/** El contenido que queda debajo del cristal: se dibuja igual que siempre y además se guarda en una capa para desenfocarlo. */
fun Modifier.comoFuenteDeCristal(fuente: FuenteCristal): Modifier = this
    .onGloballyPositioned { fuente.origen = it.positionInWindow() }
    .drawWithContent {
        // El «record» de DrawScope, no el de la capa: con el otro el contenido se pinta en pantalla y la capa queda vacía, sin nada que desenfocar.
        fuente.capa.record { this@drawWithContent.drawContent() }
        drawLayer(fuente.capa)
    }

@Composable
fun cristalActivo(): Boolean = LocalAjustesApariencia.current.cristal

internal data class PinturaCristal(val tinte: Color, val alfaTinte: Float, val brillo: Float, val bordeClaro: Color, val bordeAzul: Color)

// Los alfas se eligen para que el texto del tema se lea sobre lo peor que puede haber detrás (CristalTest lo comprueba).
internal fun pinturaCristal(oscuro: Boolean, desenfoque: Boolean, tinte: Color? = null): PinturaCristal = when {
    tinte != null -> PinturaCristal(tinte, if (desenfoque) 0.9f else 0.97f, if (oscuro) 0.1f else 0.4f,
        Color.White.copy(alpha = if (oscuro) 0.3f else 0.9f), Marca.AzulClaro.copy(alpha = 0.2f))
    oscuro -> PinturaCristal(TINTE_OSCURO, if (desenfoque) 0.9f else 0.99f, 0.1f, Color.White.copy(alpha = 0.32f), Marca.AzulClaro.copy(alpha = 0.18f))
    else -> PinturaCristal(TINTE_CLARO, if (desenfoque) 0.9f else 0.99f, 0.5f, Color.White, Marca.Azul.copy(alpha = 0.18f))
}

internal val TINTE_OSCURO = Color(0xFF0B1220)
internal val TINTE_CLARO = Color(0xFFF5F7FB)
private const val RADIO_DESENFOQUE_DP = 64

/**
 * Cristal azulado de ARVIKO: fondo translúcido, brillo arriba y borde de luz. Con [conFondo] y Android 12+ desenfoca lo que
 * pasa por debajo; sin eso (o con «Reducir animaciones» o gama baja) queda solo el vidrio translúcido, que es barato.
 * Apagado, no hace nada. [tinte] cambia el color de fondo (avisos verdes, rojos…).
 */
@Composable
fun Modifier.cristal(forma: Shape, tinte: Color? = null, conFondo: Boolean = false, casiSolido: Boolean = false): Modifier {
    val ajustes = LocalAjustesApariencia.current
    if (!ajustes.cristal) return this
    val oscuro = ajustes.esOscuro()
    val fuente = if (conFondo) LocalFuenteCristal.current else null
    val desenfocar = fuente != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !sinAnimaciones()
    val base = pinturaCristal(oscuro, desenfocar, tinte)
    val pintura = if (casiSolido) base.copy(alfaTinte = maxOf(base.alfaTinte, ALFA_CASI_SOLIDO)) else base
    val capa = rememberGraphicsLayer()
    var origen by remember { mutableStateOf(Offset.Zero) }
    return this.onGloballyPositioned { origen = it.positionInWindow() }.drawBehind {
        val contorno = forma.createOutline(size, layoutDirection, this)
        if (desenfocar && fuente != null) {
            val radio = RADIO_DESENFOQUE_DP.dp.toPx()
            capa.renderEffect = BlurEffect(radio, radio, TileMode.Clamp)
            capa.record(this, layoutDirection, size.toIntSize()) {
                translate(fuente.origen.x - origen.x, fuente.origen.y - origen.y) { drawLayer(fuente.capa) }
            }
            clipPath(Path().apply { addOutline(contorno) }) { drawLayer(capa) }
        }
        drawOutline(contorno, pintura.tinte.copy(alpha = pintura.alfaTinte))
        drawOutline(contorno, Brush.verticalGradient(0f to Color.White.copy(alpha = pintura.brillo), 0.55f to Color.Transparent))
        drawOutline(contorno, Brush.linearGradient(listOf(pintura.bordeClaro, pintura.bordeAzul, pintura.bordeClaro.copy(alpha = pintura.bordeClaro.alpha * 0.4f))),
            style = Stroke(1.dp.toPx()))
    }
}

/** Cristal con color propio y poco brillo, para botones y la tarjeta del saldo: el texto blanco encima sigue leyéndose. */
@Composable
fun Modifier.cristalDeColor(forma: Shape, colores: List<Color>, alfa: Float = ALFA_COLOR): Modifier {
    if (!cristalActivo()) return this
    return this.drawBehind {
        val contorno = forma.createOutline(size, layoutDirection, this)
        val relleno = if (colores.size == 1) Brush.linearGradient(listOf(colores[0], colores[0])) else Brush.linearGradient(colores)
        drawOutline(contorno, relleno, alpha = alfa)
        drawOutline(contorno, Brush.verticalGradient(0f to Color.White.copy(alpha = 0.26f), 0.5f to Color.Transparent))
        drawOutline(contorno, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), Marca.Cian.copy(alpha = 0.25f), Color.White.copy(alpha = 0.18f))),
            style = Stroke(1.dp.toPx()))
    }
}

internal const val ALFA_COLOR = 0.92f
// El menú lateral nunca deja leer lo de detrás, aunque el desenfoque falle o no exista en ese móvil.
internal const val ALFA_CASI_SOLIDO = 0.98f
internal val AZUL_CRISTAL = Color(0xFF0A5BD6)

/** Un aviso con su color de siempre; en cristal, translúcido. Úsalo como `color` de la Surface y el modificador a la vez. */
@Composable
fun colorDeAviso(color: Color): Color = if (cristalActivo()) Color.Transparent else color

/** Misma firma que el AlertDialog de Material: en modo cristal el cuadro es translúcido y Android desenfoca lo de detrás (12+). */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    properties: DialogProperties = DialogProperties(),
) {
    val vidrio = cristalActivo()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest, confirmButton = confirmButton,
        modifier = if (vidrio) modifier.cristal(shape) else modifier,
        dismissButton = dismissButton, icon = icon, title = title,
        text = if (vidrio) ({ DesenfocarDetras(); text?.invoke(); Unit }) else text,
        shape = shape, containerColor = if (vidrio) Color.Transparent else containerColor,
        properties = properties,
    )
}

@Composable
private fun DesenfocarDetras() {
    val ventana = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
        if (ventana != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ventana.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            ventana.attributes = ventana.attributes.apply { blurBehindRadius = 24 }
        }
    }
}
