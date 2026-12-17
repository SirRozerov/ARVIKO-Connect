package org.arviko.connect.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.datos.Bloqueo

/** Teclado numérico para el PIN (desbloquear, elegir uno nuevo o confirmar). El PIN solo vive en memoria. */
@Composable
fun TecladoPin(titulo: String, subtitulo: String?, error: String?, alCompletar: (CharArray) -> Unit, extra: @Composable () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    var pin by remember(titulo) { mutableStateOf("") }
    LaunchedEffect(error) { if (error != null) pin = "" }
    val vista = androidx.compose.ui.platform.LocalView.current
    // Sin Surface detrás, los textos salían negros también en tema oscuro (título y cifras casi invisibles).
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides c.onBackground) {
    Column(Modifier.fillMaxSize().background(c.background).systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Mascota(EstadoMascota.VACIO, tamano = 96.dp)
        Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
        subtitulo?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
        // TalkBack: «3 cifras escritas» (nunca las cifras).
        Row(Modifier.padding(vertical = 20.dp).clearAndSetSemantics {
                contentDescription = if (pin.isEmpty()) "PIN vacío" else "${pin.length} ${if (pin.length == 1) "cifra escrita" else "cifras escritas"}" },
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(maxOf(4, pin.length)) { i ->
                Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) c.primary else c.outlineVariant))
            }
        }
        Text(error ?: " ", color = c.error, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Assertive })
        Spacer(Modifier.height(12.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                fila.forEach { k ->
                    Box(Modifier.size(72.dp).clip(CircleShape).background(if (k.isEmpty()) c.background else c.surfaceContainerHigh)
                        .then(if (k.isEmpty()) Modifier else Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            vista.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                            pin = if (k == "⌫") pin.dropLast(1) else (pin + k).take(8)
                        }).semantics { contentDescription = if (k == "⌫") "Borrar" else k }, contentAlignment = Alignment.Center) {
                        Text(k, fontSize = 26.sp)
                    }
                }
            }
        }
        val listo = pin.length in 4..8
        TextButton(onClick = { val p = pin.toCharArray(); pin = ""; alCompletar(p) }, enabled = listo, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) {
            Text("Aceptar")
        }
        extra()
    }
    }
}

/** Pantalla que tapa la app mientras está bloqueada. */
@Composable
fun PantallaBloqueo(bloqueo: Bloqueo, alPedirHuella: (() -> Unit)?) {
    var error by remember { mutableStateOf<String?>(null) }
    var espera by remember { mutableLongStateOf(bloqueo.espera()) }
    LaunchedEffect(espera) { if (espera > 0) { delay(1000); espera = bloqueo.espera() } }
    LaunchedEffect(Unit) { alPedirHuella?.invoke() }
    TecladoPin("ARVIKO está bloqueada", if (espera > 0) "Demasiados intentos. Espera $espera s." else "Escribe tu PIN",
        error, alCompletar = { pin ->
            if (!bloqueo.comprobar(pin)) { error = "PIN incorrecto"; espera = bloqueo.espera() }
        }) {
        if (alPedirHuella != null) TextButton(onClick = alPedirHuella) { Text("Usar la huella") }
    }
}

/**
 * Pide el PIN antes de algo delicado (ver o editar una cuenta Nauta) si el bloqueo está activo.
 * Sin bloqueo, sigue directamente.
 */
@Composable
fun ConfirmarPin(motivo: String, alCancelar: () -> Unit, alConfirmar: () -> Unit) {
    val bloqueo = Bloqueo.de(LocalContext.current)
    if (!bloqueo.activo) { LaunchedEffect(Unit) { alConfirmar() }; return }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = alCancelar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            TecladoPin("Confirma que eres tú", motivo, error, alCompletar = { pin ->
                if (bloqueo.comprobar(pin)) alConfirmar() else error = if (bloqueo.espera() > 0) "Demasiados intentos. Espera un poco." else "PIN incorrecto"
            }) { TextButton(onClick = alCancelar) { Text("Cancelar") } }
        }
    }
}

/** Elegir PIN nuevo (dos pasos) o quitarlo (pide el actual). */
@Composable
fun DialogoPin(quitar: Boolean, bloqueo: Bloqueo, alTerminar: () -> Unit) {
    var primero by remember { mutableStateOf<CharArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = alTerminar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            when {
                quitar -> TecladoPin("Escribe tu PIN actual", "Para quitar el bloqueo", error, alCompletar = { pin ->
                    if (bloqueo.comprobar(pin)) { bloqueo.quitarPin(); alTerminar() } else error = "PIN incorrecto"
                }) { TextButton(onClick = alTerminar) { Text("Cancelar") } }
                primero == null -> TecladoPin("Elige un PIN", "De 4 a 8 cifras. No lo olvides: no se puede recuperar.", error,
                    alCompletar = { pin -> primero = pin; error = null }) { TextButton(onClick = alTerminar) { Text("Cancelar") } }
                else -> TecladoPin("Repítelo", null, error, alCompletar = { pin ->
                    val p = primero!!
                    if (pin.contentEquals(p)) { bloqueo.ponerPin(pin); p.fill('0'); alTerminar() }
                    else { pin.fill('0'); p.fill('0'); primero = null; error = "No coinciden. Empieza otra vez." }
                }) { TextButton(onClick = alTerminar) { Text("Cancelar") } }
            }
        }
    }
}

/** Aviso si se olvida el PIN: no hay forma de recuperarlo, hay que borrar los datos de la app. */
@Composable
fun AvisoOlvidoPin(alCerrar: () -> Unit) = AlertDialog(onDismissRequest = alCerrar,
    title = { Text("¿Olvidaste el PIN?") },
    text = { Text("Por seguridad no se puede recuperar. Tendrás que borrar los datos de ARVIKO en los ajustes de Android y volver a añadir tus cuentas.") },
    confirmButton = { TextButton(onClick = alCerrar) { Text("Entendido") } })
