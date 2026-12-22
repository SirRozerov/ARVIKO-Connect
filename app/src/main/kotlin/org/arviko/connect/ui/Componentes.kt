package org.arviko.connect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.sinAnimaciones

@Composable
fun Encabezado(titulo: String, modifier: Modifier = Modifier, subtitulo: String? = null) {
    Row(modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
fun Bloque(titulo: String, icono: ImageVector?, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val quieta = sinAnimaciones()
    Column(modifier.fillMaxWidth()) {
        if (titulo.isNotEmpty()) TituloLista(titulo)
        Surface(Modifier.fillMaxWidth().then(if (quieta) Modifier else Modifier.animateContentSize()),
            shape = FORMA_LISTA, color = MaterialTheme.colorScheme.surfaceContainer, border = bordeTarjeta()) {
            androidx.compose.runtime.CompositionLocalProvider(LocalEnBloque provides true) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { contenido() }
            }
        }
    }
}

// El bloque ya pone el margen de los lados: una fila dentro de él no lo repite.
private val LocalEnBloque = androidx.compose.runtime.staticCompositionLocalOf { false }

val FORMA_LISTA = RoundedCornerShape(16.dp)
val FORMA_BOTON = RoundedCornerShape(12.dp)

@Composable
fun TituloLista(titulo: String, modifier: Modifier = Modifier, accion: String? = null, alTocar: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp).heightIn(min = if (accion == null) 30.dp else 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() })
        if (accion != null) androidx.compose.material3.TextButton(onClick = alTocar, modifier = Modifier.heightIn(min = 40.dp).pulsable()) { Text(accion) }
    }
}

/** Las filas pintan su propio fondo: la línea fina entre ellas es el fondo de la lista, que asoma por el hueco de 1 dp. */
@Composable
fun ListaPlana(modifier: Modifier = Modifier, contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val borde = bordeTarjeta()
    Column(modifier.fillMaxWidth().clip(FORMA_LISTA).background(c.outlineVariant.copy(alpha = 0.7f).compositeOver(c.surfaceContainer))
        .then(if (borde != null) Modifier.border(borde, FORMA_LISTA) else Modifier),
        verticalArrangement = Arrangement.spacedBy(1.dp)) {
        androidx.compose.runtime.CompositionLocalProvider(LocalEnBloque provides false) { contenido() }
    }
}

@Composable
fun FilaPlana(titulo: String, modifier: Modifier = Modifier, detalle: String? = null, icono: ImageVector? = null, elegida: Boolean = false,
    alTocar: (() -> Unit)? = null, etiqueta: String? = null, fin: (@Composable () -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val quieta = sinAnimaciones()
    val fondo by androidx.compose.animation.animateColorAsState(
        if (elegida) org.arviko.connect.core.designsystem.Marca.Azul.copy(alpha = 0.28f).compositeOver(c.surfaceContainer) else c.surfaceContainer,
        if (quieta) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(180), label = "fila")
    Row(Modifier.fillMaxWidth().background(fondo)
        .then(if (alTocar != null) Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = etiqueta, onClick = alTocar) else Modifier)
        .then(modifier).heightIn(min = 50.dp).padding(horizontal = if (LocalEnBloque.current) 0.dp else 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icono != null) Icon(icono, null, tint = c.primary, modifier = Modifier.padding(end = 12.dp).size(21.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        if (fin != null) Box(Modifier.padding(start = 10.dp)) { fin() }
    }
}

@Composable
fun FlechaFila() = Icon(org.arviko.connect.core.designsystem.Iconos.Flecha, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))

@Composable
fun FilaInterruptor(titulo: String, detalle: String?, activo: Boolean, modifier: Modifier = Modifier, icono: ImageVector? = null, alCambiar: (Boolean) -> Unit) {
    FilaPlana(titulo, modifier.toggleable(activo, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = alCambiar), detalle, icono) {
        InterruptorAzul(activo)
    }
}

@Composable
fun InterruptorAzul(activo: Boolean, alCambiar: ((Boolean) -> Unit)? = null) = androidx.compose.material3.Switch(activo, alCambiar,
    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = AZUL_BOTON, checkedThumbColor = Color.White))

/** En sp, pero descontando la letra grande de Android: en una casilla estrecha vale más encoger que cortar la palabra. */
@Composable
internal fun letraMinima() = (9f / androidx.compose.ui.platform.LocalDensity.current.fontScale).sp

/** Resumen pequeño para ponerlo en tira: rótulo arriba y cifra debajo. */
@Composable
fun DatoChico(titulo: String, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(modifier, shape = FORMA_BOTON, color = c.surfaceContainer, border = bordeTarjeta()) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(titulo, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 1, softWrap = false,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = letraMinima(), maxFontSize = MaterialTheme.typography.labelMedium.fontSize, stepSize = 0.5.sp))
            contenido()
        }
    }
}

@Composable
fun CifraChica(texto: String, modifier: Modifier = Modifier) = Text(texto, modifier = modifier, maxLines = 1, softWrap = false,
    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = org.arviko.connect.core.designsystem.CIFRAS), fontWeight = FontWeight.Bold,
    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = letraMinima(), maxFontSize = MaterialTheme.typography.titleMedium.fontSize, stepSize = 0.5.sp))

@Composable
fun AccesoPlano(titulo: String, icono: ImageVector, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val toque = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(onClick = alTocar, interactionSource = toque, shape = FORMA_BOTON, color = c.surfaceContainer, border = bordeTarjeta(),
        modifier = modifier.heightIn(min = 48.dp).rebote(toque)) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, null, tint = c.primary, modifier = Modifier.size(21.dp))
            Text(titulo, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 10.dp),
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = letraMinima(), maxFontSize = MaterialTheme.typography.titleSmall.fontSize, stepSize = 0.5.sp))
        }
    }
}

@Composable
fun RejillaAccesos(accesos: List<Triple<String, ImageVector, () -> Unit>>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        accesos.chunked(2).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fila.forEach { (titulo, icono, accion) -> AccesoPlano(titulo, icono, Modifier.weight(1f), accion) }
                if (fila.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun BotonPlano(texto: String, modifier: Modifier = Modifier, icono: ImageVector? = null, activo: Boolean = true, principal: Boolean = false,
    fondo: Color? = null, tinta: Color? = null, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val toque = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val color = fondo ?: if (principal && activo) AZUL_BOTON else c.surfaceContainerHigh
    val letra = tinta ?: if (principal && activo) Color.White else c.onSurface
    val vidrio = principal && activo && cristalActivo()
    Surface(onClick = alTocar, enabled = activo, interactionSource = toque, shape = FORMA_BOTON, border = if ((principal && activo) || fondo != null) null else bordeTarjeta(),
        color = if (vidrio) Color.Transparent else color, contentColor = letra.copy(alpha = if (activo) 1f else 0.5f),
        modifier = modifier.heightIn(min = 48.dp).rebote(toque).then(if (vidrio) Modifier.cristalDeColor(FORMA_BOTON, listOf(AZUL_CRISTAL)) else Modifier)) {
        Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (icono != null) Icon(icono, null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
            Text(texto, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = letraMinima(), maxFontSize = MaterialTheme.typography.labelLarge.fontSize, stepSize = 0.5.sp))
        }
    }
}

/** Pastilla pequeña: «hace 2 h», «35 días», «2 GB». */
@Composable
fun Etiqueta(texto: String, fondo: Color, color: Color, icono: ImageVector? = null) {
    Surface(shape = RoundedCornerShape(50), color = fondo, contentColor = color) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icono != null) Icon(icono, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun CajaIcono(icono: ImageVector, color: Color, tamano: Dp = 36.dp) {
    Box(Modifier.size(tamano), contentAlignment = Alignment.Center) {
        Icon(icono, contentDescription = null, tint = color, modifier = Modifier.size(tamano * 0.62f))
    }
}

/** Azul de marca para el botón principal: blanco encima da 4,56:1 (AA) en oscuro y en claro. */
val AZUL_BOTON = Color(0xFF0A6CFF)

/**
 * El ÚNICO botón principal de la app: sólido #0A6CFF y texto blanco. Secundario = OutlinedButton;
 * destructivo = rojo (cerrar sesión, borrar). Así todos los botones se ven de la misma familia.
 */
@Composable
fun BotonPrincipal(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = FORMA_BOTON,
    colors: androidx.compose.material3.ButtonColors = androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = AZUL_BOTON, contentColor = Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    vidrio: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val deCristal = vidrio && enabled && cristalActivo()
    androidx.compose.material3.Button(onClick = onClick,
        modifier = (if (interactionSource == null) modifier.pulsable(enabled) else modifier).then(if (deCristal) Modifier.cristalDeColor(shape, listOf(AZUL_CRISTAL)) else Modifier),
        enabled = enabled, shape = shape,
        colors = if (deCristal) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White) else colors,
        elevation = null, contentPadding = contentPadding, interactionSource = interactionSource, content = content)
}

/** Solo el tema claro lleva borde: la tarjeta blanca se pierde en el fondo gris; en oscuro el color ya la separa. */
@Composable
fun bordeTarjeta(color: Color = MaterialTheme.colorScheme.outlineVariant): androidx.compose.foundation.BorderStroke? =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) null else androidx.compose.foundation.BorderStroke(1.dp, color)

/** Misma firma que el de Material, con las esquinas de los demás botones de ARVIKO en vez de una pastilla. */
@Composable
fun OutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: androidx.compose.ui.graphics.Shape = FORMA_BOTON,
    colors: androidx.compose.material3.ButtonColors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(),
    contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    androidx.compose.material3.OutlinedButton(onClick, modifier, enabled, shape, colors, content = contenido)

@Composable
fun Modifier.conBordeClaro(): Modifier = bordeTarjeta()?.let { border(it, FORMA_BOTON) } ?: this

@Composable
fun acentoElegido(): Color = org.arviko.connect.core.designsystem.Marca.AzulClaro
