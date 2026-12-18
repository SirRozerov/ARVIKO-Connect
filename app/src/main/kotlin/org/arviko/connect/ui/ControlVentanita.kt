package org.arviko.connect.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.red.Ventanita

const val NOTA_BATERIA_VENTANITA = "Gasta muy poca batería: solo mide con la pantalla encendida y se para sola al apagarla."

/** Enciende y apaga la ventanita de velocidad y pide el permiso de «mostrar sobre otras apps» solo si falta, siempre explicándolo antes. */
@Stable
class ControlVentanita(private val c: Context) {
    var activa by mutableStateOf(Ventanita.activa(c)); private set
    var explicando by mutableStateOf(false)
    private var esperandoPermiso = false

    fun poner(si: Boolean) {
        if (si && !Ventanita.puede(c)) { explicando = true; return }
        Ventanita.activar(c, si)
        activa = Ventanita.activa(c)
    }

    fun abrirPermiso() {
        explicando = false; esperandoPermiso = true
        runCatching { c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.packageName))) }
    }

    fun alVolver() {
        if (esperandoPermiso && Ventanita.puede(c)) Ventanita.activar(c, true)
        esperandoPermiso = false
        if (Ventanita.activa(c) && !Ventanita.puede(c)) Ventanita.activar(c, false)
        activa = Ventanita.activa(c)
    }
}

@Composable
fun rememberControlVentanita(): ControlVentanita {
    val c = LocalContext.current
    val control = remember { ControlVentanita(c) }
    LifecycleResumeEffect(Unit) { control.alVolver(); onPauseOrDispose { } }
    return control
}

@Composable
fun DialogoPermisoVentanita(control: ControlVentanita) {
    if (!control.explicando) return
    AlertDialog(onDismissRequest = { control.explicando = false },
        title = { Text("Permiso para mostrarse encima") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Para que la ventanita se vea encima de otras apps, Android pide el permiso «Mostrar sobre otras apps». En la pantalla que se abre, busca ARVIKO Connect y actívalo; luego vuelve aquí.")
                Text("ARVIKO solo lo usa para la ventanita, y puedes quitarlo cuando quieras. $NOTA_BATERIA_VENTANITA",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = control::abrirPermiso, modifier = Modifier.pulsable()) { Text("Abrir permiso") } },
        dismissButton = { TextButton(onClick = { control.explicando = false }, modifier = Modifier.pulsable()) { Text("Ahora no") } })
}

/** Botón azul de la pantalla Nauta: un toque enciende o apaga la ventanita. */
@Composable
fun BotonVentanita(control: ControlVentanita, modifier: Modifier = Modifier) {
    BotonPrincipal(onClick = { control.poner(!control.activa) }, shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        Mascota(EstadoMascota.ALEGRE, tamano = 36.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("Ventanita de velocidad", style = MaterialTheme.typography.titleSmall)
            Text(if (control.activa) "Encendida. Toca para quitarla." else "Ver la velocidad encima de otras apps",
                style = MaterialTheme.typography.bodySmall)
        }
    }
    DialogoPermisoVentanita(control)
}
