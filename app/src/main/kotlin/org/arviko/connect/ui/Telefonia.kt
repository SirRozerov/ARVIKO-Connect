package org.arviko.connect.ui

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.arviko.connect.core.catalog.CodigoUssd
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.telefonia.Sim
import org.arviko.connect.telefonia.Sims
import org.arviko.connect.telefonia.abrirMarcador
import java.time.LocalDate

/** Código del catálogo → tipo de consulta (null si no es una consulta que ARVIKO guarde). */
fun CodigoUssd.tipoConsulta(): TipoConsulta? = when (id) {
    "saldo" -> TipoConsulta.SALDO
    "bono" -> TipoConsulta.BONO
    "datos" -> TipoConsulta.DATOS
    "voz" -> TipoConsulta.VOZ
    "sms" -> TipoConsulta.SMS
    "amigos" -> TipoConsulta.AMIGOS
    "validacion" -> TipoConsulta.VALIDACION
    "proxima_recarga" -> TipoConsulta.PROXIMA_RECARGA
    else -> null
}

/**
 * Estado de la parte de teléfono, compartido por todas las pestañas: SIM elegida, consultas en curso,
 * últimas respuestas guardadas y cómo reacciona ARVIKO (cargando, éxito, error).
 */
class Telefonia internal constructor(
    private val contexto: Context,
    private val repo: RepositorioConsultas,
    private val alcance: CoroutineScope,
) {
    var sims by mutableStateOf(Sims.lista(contexto)); private set
    var sim by mutableStateOf(Sims.elegida(contexto, sims)); private set
    var enCurso by mutableStateOf<TipoConsulta?>(null); private set
    var mascota by mutableStateOf<EstadoMascota?>(null); private set
    var aviso by mutableStateOf<String?>(null); private set
    internal var pendiente by mutableStateOf<Pair<TipoConsulta, String>?>(null)
    internal var pedirPermiso: () -> Unit = {}

    val hayVariasRanuras get() = Sims.ranuras(contexto) > 1
    val puedeListarSims get() = Sims.puedeListar(contexto)

    fun refrescarSims() { sims = Sims.lista(contexto); sim = Sims.elegida(contexto, sims) }
    fun elegir(s: Sim) { Sims.elegir(contexto, s); sim = s }

    fun consultar(tipo: TipoConsulta, codigo: String) {
        if (enCurso != null) return
        val subId = sim?.subId ?: -1
        enCurso = tipo; mascota = EstadoMascota.CARGANDO; aviso = null
        alcance.launch {
            val r = repo.consultar(subId, tipo, codigo)
            enCurso = null
            when (r) {
                is RespuestaUssd.Correcta -> mascota = EstadoMascota.EXITO
                is RespuestaUssd.Fallida -> { mascota = EstadoMascota.ERROR; aviso = r.motivo }
                RespuestaUssd.SinPermiso -> { mascota = null; pendiente = tipo to codigo }
            }
            if (r !is RespuestaUssd.SinPermiso) { delay(3500); if (enCurso == null) mascota = null }
        }
    }

    /** Sin permiso: el marcador con el código (la respuesta de ETECSA la verá la persona en pantalla). */
    internal fun alMarcador(codigo: String) = abrirMarcador(contexto, codigo)

    fun marcar(codigo: String) = abrirMarcador(contexto, codigo)

    @Composable fun ultimas(): State<List<ConsultaGuardada>> =
        remember(sim) { repo.ultimas(sim?.subId ?: -1) }.collectAsState(emptyList())

    @Composable fun recargas(): State<List<RecargaApuntada>> =
        remember(sim) { repo.recargas(sim?.subId ?: -1) }.collectAsState(emptyList())

    fun anotarRecarga(dia: LocalDate, importe: Long) = alcance.launch { repo.anotarRecarga(sim?.subId ?: -1, dia, importe) }
    fun borrarRecarga(id: Long) = alcance.launch { repo.borrarRecarga(id) }
}

val LocalTelefonia = staticCompositionLocalOf<Telefonia?> { null }

@Composable
fun ConTelefonia(contenido: @Composable () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val t = remember { Telefonia(contexto, RepositorioConsultas.de(contexto), alcance) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        val p = t.pendiente; t.pendiente = null
        if (p != null) { if (concedido) t.consultar(p.first, p.second) else t.alMarcador(p.second) }
    }
    t.pedirPermiso = { permiso.launch(Manifest.permission.CALL_PHONE) }
    CompositionLocalProvider(LocalTelefonia provides t) {
        contenido()
        t.pendiente?.let { (_, codigo) ->
            // Explicación antes de pedir el permiso «Teléfono» de Android.
            AlertDialog(onDismissRequest = { t.pendiente = null },
                title = { Text("Permiso para consultar") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Para mandar el código $codigo y leer la respuesta de ETECSA, Android pide el permiso «Teléfono».")
                    Text("ARVIKO solo lo usa para las consultas que tú pulses. No hace llamadas ni compras por su cuenta.")
                } },
                confirmButton = { Button(onClick = { t.pedirPermiso() }) { Text("Dar permiso") } },
                dismissButton = { TextButton(onClick = { t.pendiente = null; t.alMarcador(codigo) }) { Text("Marcar yo") } })
        }
    }
}

/** Las SIM para elegir; con dos ranuras y sin permiso, un botón para pedirlo. */
@Composable
fun ElegirSim(t: Telefonia) {
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { t.refrescarSims() }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        t.sims.forEach { s ->
            FilterChip(selected = s.subId == t.sim?.subId, onClick = { t.elegir(s) },
                label = { Text(if (t.sims.size > 1) "SIM ${s.ranura} · ${s.nombre}" else s.nombre) },
                modifier = Modifier.heightIn(min = 40.dp))
        }
        if (t.hayVariasRanuras && !t.puedeListarSims) {
            TextButton(onClick = { permiso.launch(Manifest.permission.READ_PHONE_STATE) }, modifier = Modifier.heightIn(min = 40.dp)) {
                Text("Ver mis dos SIM")
            }
        }
    }
}
