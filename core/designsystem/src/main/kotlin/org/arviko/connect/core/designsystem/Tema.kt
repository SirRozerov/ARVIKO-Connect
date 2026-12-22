package org.arviko.connect.core.designsystem

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tema de ARVIKO Connect.
 *
 * Misma BASE que ARVIKO Shop (fondos «Noche acogedora» y «Día suave», formas redondeadas, Inter y
 * espaciado), para que se note que son de la misma familia. Sin violeta: azules y cian de la familia
 * ARVIKO (Roz, 9 dic 2026).
 */
object Marca {
    /** Colores del logo de ARVIKO (comunes a toda la familia). */
    val Azul = Color(0xFF0A6CFF)
    val Cian = Color(0xFF1BFBFD)
    val Fondo = Color(0xFF01020B)

    /** Azul claro y oro de la familia ARVIKO (Shop, Lab y la web). Sin violeta (Roz, 9 dic 2026). */
    val AzulClaro = Color(0xFF3D8BFF)
    val Oro = Color(0xFFFFC850)
}

/** Ajustes de apariencia que elige la persona (Ajustes → Apariencia). */
enum class ModoTema(val titulo: String) { SISTEMA("Sistema"), OSCURO("Oscuro"), CLARO("Claro") }

@Immutable
data class AjustesApariencia(
    val modo: ModoTema = ModoTema.SISTEMA,
    /** Apagado de fábrica: lo enciende la persona si la app le va lenta o le molesta el movimiento. */
    val reducirAnimaciones: Boolean = false,
    /** Tamaño de letra de la app (como en ARVIKO Shop), además del que ya pida Android. */
    val tamanoLetra: TamanoLetra = TamanoLetra.NORMAL,
    /** En el tema oscuro, fondo totalmente negro: en pantallas OLED gasta menos batería. */
    val negroPuro: Boolean = false,
    /** Apagado de fábrica: el cristal cuesta batería y va lento en teléfonos modestos. */
    val cristal: Boolean = false,
)

/** Mismas opciones y nombres que ARVIKO Shop. */
enum class TamanoLetra(val titulo: String, val escala: Float) { NORMAL("Normal", 1f), GRANDE("Grande", 1.15f), MUY_GRANDE("Muy grande", 1.3f) }

@Composable
fun AjustesApariencia.esOscuro(): Boolean = when (modo) {
    ModoTema.OSCURO -> true
    ModoTema.CLARO -> false
    ModoTema.SISTEMA -> isSystemInDarkTheme()
}

// Base de Shop (fondos, superficies, textos) + acento de Connect (primary, secondary, tertiary).
private val Oscuro = darkColorScheme(
    primary = Color(0xFF7AA2FF), onPrimary = Color(0xFF0B1A4D),
    primaryContainer = Color(0xFF0B3A94), onPrimaryContainer = Color(0xFFE3E9FF),
    // Un solo acento: azul ARVIKO (Roz, 22 dic 2026). El cian queda para la mascota y el logo.
    secondary = Color(0xFF7AA2FF), onSecondary = Color(0xFF0B1A4D),
    // Fondo de botones tonales, chips elegidos y SIM: azul ARVIKO, no verde azulado (Roz, 17 dic 2026). Blanco encima ≈ 6:1.
    secondaryContainer = Color(0xFF0A5BD6), onSecondaryContainer = Color.White,
    tertiary = Color(0xFFFFD38A), onTertiary = Color(0xFF3A2600),
    // Premium ARVIKO (9 dic 2026): fondo casi negro azulado, tarjetas #0B1226 con borde fino #18223F.
    background = Color(0xFF01020B), onBackground = Color(0xFFF3F1FF),
    surface = Color(0xFF01020B), onSurface = Color(0xFFF3F1FF),
    surfaceVariant = Color(0xFF18223F), onSurfaceVariant = Color(0xFFA9B4D9),
    surfaceContainerLowest = Color(0xFF000105), surfaceContainerLow = Color(0xFF070C1B),
    surfaceContainer = Color(0xFF0B1226), surfaceContainerHigh = Color(0xFF111A33),
    surfaceContainerHighest = Color(0xFF18223F),
    outline = Color(0xFF34406B), outlineVariant = Color(0xFF18223F),
    error = Color(0xFFFF8A8A), onError = Color(0xFF3A0000),
    errorContainer = Color(0xFF4A1620), onErrorContainer = Color(0xFFFFDAD6),
)

// Claro con contraste (Roz, 17 dic 2026: el anterior «se veía horrible»): fondo gris azulado, tarjetas blancas con borde
// visible y todos los acentos en azul ARVIKO (antes el secundario era verde azulado). Textos secundarios ≥ 4,5:1.
private val Claro = lightColorScheme(
    primary = Color(0xFF0A5BD6), onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF), onPrimaryContainer = Color(0xFF062A6B),
    secondary = Color(0xFF0A5BD6), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8FF), onSecondaryContainer = Color(0xFF0B2C7A),
    tertiary = Color(0xFF9A5C00), onTertiary = Color.White,
    background = Color(0xFFE8EDF7), onBackground = Color(0xFF0F1433),
    surface = Color(0xFFE8EDF7), onSurface = Color(0xFF0F1433),
    surfaceVariant = Color(0xFFDDE4F3), onSurfaceVariant = Color(0xFF3B4466),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF4F6FC),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF0F3FA),
    surfaceContainerHighest = Color(0xFFDCE3F2),
    outline = Color(0xFF8E9AC0), outlineVariant = Color(0xFFC3CDE6),
    error = Color(0xFFC62828), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

/** Colores con significado propio (avisos), que Material 3 no trae. */
@Immutable
data class ColoresEstado(
    val bien: Color, val bienFondo: Color,
    val aviso: Color, val avisoFondo: Color,
)

private val EstadoOscuro = ColoresEstado(Color(0xFF69F0AE), Color(0xFF0F3A2A), Color(0xFFFFC94D), Color(0xFF3A2A05))
private val EstadoClaro = ColoresEstado(Color(0xFF1B7A3E), Color(0xFFDDF5E5), Color(0xFF8A5A00), Color(0xFFFFF0C7))

/** Formas redondeadas y amables (las mismas que Shop). */
private val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

/** Espaciado común: todas las pantallas usan estos pasos. */
@Immutable
data class Espaciado(
    val xs: Dp = 4.dp,
    val s: Dp = 6.dp,
    val m: Dp = 8.dp,
    val l: Dp = 14.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 28.dp,
)

/** Inter (licencia OFL, docs/licencias/Inter-OFL.txt): fuente variable, un solo archivo con todos los pesos. */
@OptIn(ExperimentalTextApi::class)
val Inter = FontFamily(
    listOf(400 to FontWeight.Normal, 500 to FontWeight.Medium, 600 to FontWeight.SemiBold, 700 to FontWeight.Bold, 800 to FontWeight.ExtraBold).map { (w, peso) ->
        Font(R.font.inter, peso, variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

/** Cifras de igual ancho: saldos y precios quedan alineados. */
const val CIFRAS = "tnum"

private fun tipografia(): Typography {
    val t = Typography()
    fun TextStyle.inter(tamano: Int, renglon: Int, peso: FontWeight? = null, espacio: Double = 0.0) =
        copy(fontFamily = Inter, fontWeight = peso ?: fontWeight, fontSize = tamano.sp, lineHeight = renglon.sp, letterSpacing = espacio.sp)
    return t.copy(
        displayLarge = t.displayLarge.inter(44, 50, FontWeight.ExtraBold, -1.2),
        displayMedium = t.displayMedium.inter(34, 40, FontWeight.ExtraBold, -1.0),
        displaySmall = t.displaySmall.inter(28, 34, FontWeight.ExtraBold, -0.8),
        headlineLarge = t.headlineLarge.inter(26, 32, FontWeight.Bold, -0.6),
        headlineMedium = t.headlineMedium.inter(22, 28, FontWeight.Bold, -0.5),
        headlineSmall = t.headlineSmall.inter(20, 26, FontWeight.SemiBold, -0.3),
        titleLarge = t.titleLarge.inter(19, 24, FontWeight.SemiBold, -0.3),
        titleMedium = t.titleMedium.inter(15, 20, FontWeight.SemiBold),
        titleSmall = t.titleSmall.inter(14, 18, FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.inter(15, 20), bodyMedium = t.bodyMedium.inter(14, 19), bodySmall = t.bodySmall.inter(12, 16),
        labelLarge = t.labelLarge.inter(14, 18, FontWeight.SemiBold), labelMedium = t.labelMedium.inter(12, 16, FontWeight.Medium),
        labelSmall = t.labelSmall.inter(11, 14, FontWeight.Medium),
    )
}

val LocalAjustesApariencia = staticCompositionLocalOf { AjustesApariencia() }
val LocalColoresEstado = staticCompositionLocalOf { EstadoOscuro }
val LocalEspaciado = staticCompositionLocalOf { Espaciado() }

/** Letra final: la de Android por la de la app, sin pasar de 2× salvo que Android ya pida más. */
fun escalaLetra(sistema: Float, tamano: TamanoLetra): Float = minOf(sistema * tamano.escala, maxOf(2f, sistema))

/** Negro puro: fondos #000 de verdad y superficies casi negras (los textos y acentos no cambian). */
private val OscuroNegro = Oscuro.copy(
    background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF07080F), surfaceContainer = Color(0xFF0D0F1C), surfaceContainerHigh = Color(0xFF161A2E),
    surfaceContainerHighest = Color(0xFF1F2440), surfaceVariant = Color(0xFF161A2E),
    outline = Color(0xFF353C63), outlineVariant = Color(0xFF22284A),
)

/** Colores de la app según los ajustes (para pruebas de contraste). */
fun esquemaDe(oscuro: Boolean, negroPuro: Boolean) = if (oscuro) (if (negroPuro) OscuroNegro else Oscuro) else Claro

@Composable
fun ConnectTheme(ajustes: AjustesApariencia = AjustesApariencia(), contenido: @Composable () -> Unit) {
    val oscuro = ajustes.esOscuro()
    val densidad = LocalDensity.current
    val densidadFinal = remember(densidad, ajustes.tamanoLetra) {
        Density(densidad.density, escalaLetra(densidad.fontScale, ajustes.tamanoLetra))
    }
    CompositionLocalProvider(
        LocalAjustesApariencia provides ajustes,
        LocalColoresEstado provides if (oscuro) EstadoOscuro else EstadoClaro,
        LocalEspaciado provides Espaciado(),
        LocalDensity provides densidadFinal,
    ) {
        MaterialTheme(colorScheme = esquemaDe(oscuro, ajustes.negroPuro), typography = remember { tipografia() }, shapes = Formas, content = contenido)
    }
}

@Composable
fun esNegroPuro(): Boolean = LocalAjustesApariencia.current.let { it.negroPuro && it.esOscuro() }

/** Atajos: `ConnectTheme.espaciado.l`, `ConnectTheme.estado.bien`. */
object ConnectTheme {
    val espaciado: Espaciado @Composable get() = LocalEspaciado.current
    val estado: ColoresEstado @Composable get() = LocalColoresEstado.current
}

/**
 * Sin animaciones: lo pidió la persona en Ajustes o Android las tiene quitadas (escala de animación
 * 0 en Opciones de desarrollador o Accesibilidad). Entonces todo se queda quieto.
 */
@Composable
fun sinAnimaciones(): Boolean {
    val contexto = LocalContext.current
    val sistema = remember(contexto) {
        Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    return LocalAjustesApariencia.current.reducirAnimaciones || sistema || LocalGamaBaja.current
}

/** Teléfono modesto: la app se queda quieta (sin fondos, confeti ni bucles); ARVIKO solo cambia de cara. */
val LocalGamaBaja = androidx.compose.runtime.staticCompositionLocalOf { false }

fun esGamaBaja(c: android.content.Context): Boolean {
    val am = c.getSystemService(android.app.ActivityManager::class.java) ?: return false
    val memoria = android.app.ActivityManager.MemoryInfo().also(am::getMemoryInfo)
    @Suppress("DEPRECATION")
    val hz = (c.getSystemService(android.view.WindowManager::class.java))?.defaultDisplay?.refreshRate ?: 60f
    return decidirGamaBaja(am.isLowRamDevice, am.memoryClass, memoria.totalMem, hz)
}

// memoryClass 0 o RAM 0: Android no lo dijo (pasa en emuladores raros); no se castiga por eso.
fun decidirGamaBaja(ramBaja: Boolean, memoryClassMb: Int, ramTotal: Long, hz: Float): Boolean =
    ramBaja || memoryClassMb in 1 until 192 || ramTotal in 1..2_300_000_000L || hz in 1f..55f
