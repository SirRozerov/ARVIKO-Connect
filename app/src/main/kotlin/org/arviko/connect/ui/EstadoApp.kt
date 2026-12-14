package org.arviko.connect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.antiguedad

/** Lo que el probador necesita para contar qué ve. Solo lee lo guardado y el estado del teléfono: nunca pregunta a ETECSA. */
@Composable
fun PantallaEstado(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val t = LocalTelefonia.current
    var red by remember { mutableStateOf(leerRed(contexto)) }
    var conexion by remember { mutableStateOf(conexionActual(contexto)) }
    LifecycleResumeEffect(Unit) { red = leerRed(contexto); conexion = conexionActual(contexto); onPauseOrDispose { } }
    var espera by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) { espera = (org.arviko.connect.telefonia.VentanaEtecsa.restanteMs(contexto) + 999) / 1000; delay(1000) }
    }
    val saldo = t?.ultimas()?.value.orEmpty().firstOrNull { it.tipo == TipoConsulta.SALDO.name }
    Column(modifier.testTag("estado-app"), verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.m)) {
        Bloque("Tu saldo", Iconos.Saldo) {
            Fila(lineaSaldo(saldo, System.currentTimeMillis()))
        }
        Bloque("Red", Iconos.Senal) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (red.isEmpty()) Fila("Este teléfono no tiene línea móvil.")
                red.forEach { r ->
                    Fila(listOfNotNull(r.sim, r.operador, r.generacion, textoNivel(r.nivel),
                        r.datosEncendidos?.let { if (it) "datos encendidos" else "datos apagados" }).joinToString(" · "))
                }
                Fila("Internet: " + (conexion ?: "sin conexión"))
            }
        }
        Bloque("ETECSA", Iconos.Reloj) {
            Fila(lineaEspera(espera, t?.enCurso != null))
        }
        Bloque("Permisos", Iconos.Candado) { EstadoPermisos() }
        Text("ARVIKO ${org.arviko.connect.BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Fila(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = CIFRAS), modifier = Modifier.semantics(mergeDescendants = true) {})
}

internal fun lineaSaldo(saldo: ConsultaGuardada?, ahora: Long): String {
    saldo ?: return "Aún no has consultado el saldo desde ARVIKO."
    val v = principalDe(TipoConsulta.SALDO, saldo.respuesta)?.cantidad
    val cuanto = (v as? Cantidad.Dinero)?.let { "${cantidadTexto(it.centimos / 100.0)} ${it.moneda}" } ?: "respuesta sin saldo"
    return "$cuanto · actualizado ${antiguedad(saldo.fechaMs, ahora)}"
}

internal fun lineaEspera(segundos: Long, enCurso: Boolean): String = when {
    enCurso -> "Hay una consulta en marcha."
    segundos > 0 -> "Espera activa: faltan $segundos s para poder consultar (ETECSA termina la operación anterior)."
    else -> "Sin espera: puedes consultar."
}
