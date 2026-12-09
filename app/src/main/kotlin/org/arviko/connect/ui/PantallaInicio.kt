package org.arviko.connect.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.ResultadoParseo
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.model.TipoSaldo
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.core.parser.EstimadorRecarga
import org.arviko.connect.core.parser.ParserRecarga
import org.arviko.connect.core.parser.ParserUssd
import org.arviko.connect.core.parser.Recarga
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.ContadorSesion
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.datos.antiguedad
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Inicio: la SIM elegida con lo último que dijo ETECSA (saldo, bono, datos, cuándo se puede
 * recargar), accesos rápidos y, si está abierta, la sesión Nauta. Nada es inventado: sin consulta
 * se dice «aún no has consultado».
 */
@Composable
fun PantallaInicio(irA: (Pestana) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTelefonia.current
    val e = ConnectTheme.espaciado
    val catalogo = remember { CargadorCatalogo.incluido() }
    val codigos = remember { catalogo.codigos.associateBy { it.id } }
    val ultimas = t?.ultimas()?.value.orEmpty().associateBy { it.tipo }
    val recargas = t?.recargas()?.value.orEmpty()
    val consultar: (String) -> Unit = { id ->
        codigos[id]?.let { cod -> cod.tipoConsulta()?.let { t?.consultar(it, cod.codigo) } }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        Encabezado("Tus líneas", subtitulo = "ARVIKO Connect", mascota = t?.mascota)
        if (t != null) ElegirSim(t)
        t?.aviso?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = ConnectTheme.estado.aviso,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        TarjetaRecarga(ultimas[TipoConsulta.PROXIMA_RECARGA.name], recargas,
            consultando = t?.enCurso == TipoConsulta.PROXIMA_RECARGA,
            alConsultar = { consultar("proxima_recarga") },
            alAnotar = { dia, importe -> t?.anotarRecarga(dia, importe) },
            alBorrar = { t?.borrarRecarga(it) }, modifier = Modifier.aparecer(0))
        TarjetaSaldo(ultimas, t?.enCurso, consultar, Modifier.aparecer(1))
        Text("Accesos rápidos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = e.s).aparecer(2))
        AccesosRapidos(Modifier.aparecer(3)) { a ->
            when (a.accion) {
                is AccionAcceso.Consulta -> consultar(a.accion.id)
                is AccionAcceso.Marcar -> t?.marcar(codigos[a.accion.id]?.codigo.orEmpty())
                is AccionAcceso.Ir -> irA(a.accion.pestana)
            }
        }
        TarjetaNauta({ irA(Pestana.NAUTA) }, Modifier.aparecer(4))
    }
}

/* ---------- Recarga (RF-T8) ---------- */

private val FECHA_LARGA = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

/**
 * Qué enseñar en la tarjeta de recarga. Manda la respuesta de ETECSA (*222*732#); sin ella, el
 * cálculo con las recargas apuntadas (estimado). Null = no hay nada todavía.
 */
internal fun estadoRecarga(respuesta: String?, recargas: List<Recarga>, hoy: LocalDate): EstadoRecarga? = when {
    respuesta != null -> ParserRecarga.parsear(respuesta, hoy)
    recargas.isNotEmpty() -> EstimadorRecarga.estimar(recargas, hoy)
    else -> null
}

/** «Podrás recargar después del 27 de diciembre» + «Faltan 19 días» o «Ya puedes recargar». */
internal fun textosRecarga(estado: EstadoRecarga, hoy: LocalDate): Pair<String, String?> = when (estado) {
    is EstadoRecarga.Bloqueada -> {
        val n = estado.diasQueFaltan(hoy)
        "Podrás recargar después del ${FECHA_LARGA.format(estado.posteriorA)}" to
            (if (n == 1L) "Falta 1 día" else "Faltan $n días")
    }
    is EstadoRecarga.Disponible -> "Ya puedes recargar" to
        estado.restanteCup?.let { "Hasta $it CUP más este mes" }
    is EstadoRecarga.SinInterpretar -> estado.respuestaCruda to null
}

@Composable
private fun TarjetaRecarga(
    ultima: ConsultaGuardada?,
    apuntadas: List<RecargaApuntada>,
    consultando: Boolean,
    alConsultar: () -> Unit,
    alAnotar: (LocalDate, Long) -> Unit,
    alBorrar: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    val hoy = LocalDate.now()
    val recargas = apuntadas.map { Recarga(LocalDate.ofEpochDay(it.diaEpoca), it.importeCup) }
    val estado = estadoRecarga(ultima?.respuesta, recargas, hoy)
    var anotando by rememberSaveable { mutableStateOf(false) }

    Bloque("Próxima recarga", Iconos.Recargar, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(e.s)) {
            if (estado == null) {
                Text("Aún no sé cuándo puedes recargar. Consulta a ETECSA y te lo digo con fecha.",
                    style = MaterialTheme.typography.bodyMedium)
            } else {
                val (principal, detalle) = textosRecarga(estado, hoy)
                val estimado = (estado as? EstadoRecarga.Bloqueada)?.estimado ?: (estado as? EstadoRecarga.Disponible)?.estimado ?: false
                Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    if (estado is EstadoRecarga.SinInterpretar) {
                        Etiqueta("Por confirmar", ConnectTheme.estado.avisoFondo, ConnectTheme.estado.aviso)
                        Text(principal, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        Text(principal, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        detalle?.let {
                            Text(it, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS), color = c.secondary)
                        }
                    }
                    Text(
                        when {
                            ultima != null -> "ETECSA · ${antiguedad(ultima.fechaMs, System.currentTimeMillis())}"
                            estimado -> "Estimado con tus recargas apuntadas"
                            else -> ""
                        },
                        style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(e.s)) {
                val toque = remember { MutableInteractionSource() }
                Button(onClick = alConsultar, enabled = !consultando, interactionSource = toque,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).rebote(toque)) {
                    Text(if (consultando) "Consultando…" else "Consultar *222*732#", textAlign = TextAlign.Center)
                }
                OutlinedButton(onClick = { anotando = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Anotar recarga", textAlign = TextAlign.Center)
                }
            }
            if (ultima == null && apuntadas.isNotEmpty()) {
                apuntadas.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${LocalDate.ofEpochDay(r.diaEpoca).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))} · ${r.importeCup} CUP",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { alBorrar(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Quitar") }
                    }
                }
            }
        }
    }
    if (anotando) DialogoAnotarRecarga({ anotando = false }) { dia, importe -> alAnotar(dia, importe); anotando = false }
}

@Composable
private fun DialogoAnotarRecarga(alCerrar: () -> Unit, alGuardar: (LocalDate, Long) -> Unit) {
    val formato = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    var fecha by rememberSaveable { mutableStateOf(LocalDate.now().format(formato)) }
    var importe by rememberSaveable { mutableStateOf("") }
    val dia = runCatching { LocalDate.parse(fecha.trim(), formato) }.getOrNull()?.takeIf { !it.isAfter(LocalDate.now()) }
    val cup = importe.trim().toLongOrNull()?.takeIf { it in 1..100_000 }
    AlertDialog(onDismissRequest = alCerrar,
        title = { Text("Anotar recarga") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Si ETECSA no responde, ARVIKO calcula la fecha con lo que apuntes aquí (estimado).",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha (dd-mm-aaaa)") }, singleLine = true,
                    isError = dia == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(importe, { importe = it.filter(Char::isDigit) }, label = { Text("Importe en CUP") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = { Button(onClick = { if (dia != null && cup != null) alGuardar(dia, cup) }, enabled = dia != null && cup != null) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } })
}

/* ---------- Saldo, bono y datos ---------- */

/** Texto corto de una cantidad: «245,50 CUP», «1,5 GB», «12 min», «20 SMS». */
internal fun Cantidad.texto(): String = when (this) {
    is Cantidad.Dinero -> "${cantidadTexto(centimos / 100.0)} $moneda"
    is Cantidad.Datos -> if (bytes >= 1L shl 30) "${"%.2f".format(Locale.ROOT, bytes / (1L shl 30).toDouble()).trimEnd('0').trimEnd('.').replace('.', ',')} GB"
        else "${bytes / (1L shl 20)} MB"
    is Cantidad.Tiempo -> "${segundos / 60} min"
    is Cantidad.Mensajes -> "$cantidad SMS"
}

@Composable
private fun TarjetaSaldo(ultimas: Map<String, ConsultaGuardada>, enCurso: TipoConsulta?, consultar: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val estado = ConnectTheme.estado
    val ahora = System.currentTimeMillis()
    val saldo = ultimas[TipoConsulta.SALDO.name]
    val principal = saldo?.let { ParserUssd.parsear(TipoConsulta.SALDO, it.respuesta) as? ResultadoParseo.Interpretado }
        ?.saldos?.firstOrNull { it.tipo == TipoSaldo.PRINCIPAL }?.cantidad as? Cantidad.Dinero

    Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(ConnectTheme.espaciado.l), verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Saldo", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (saldo != null) {
                    val vieja = ahora - saldo.fechaMs > 24 * 3600_000L
                    Etiqueta(antiguedad(saldo.fechaMs, ahora), if (vieja) estado.avisoFondo else c.surfaceContainerHighest,
                        if (vieja) estado.aviso else c.onSurfaceVariant, Iconos.Reloj)
                }
            }
            when {
                principal != null -> Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    CifraAnimada(cantidadTexto(principal.centimos / 100.0),
                        MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = CIFRAS), FontWeight.Bold)
                    Text(" ${principal.moneda}", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp))
                }
                saldo != null -> RespuestaEtecsa(saldo.respuesta, antiguedad(saldo.fechaMs, ahora))
                else -> Text("Aún no has consultado el saldo de esta SIM.", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
                MiniDato("Bono", ultimas[TipoConsulta.BONO.name], TipoConsulta.BONO, ahora, Modifier.weight(1f))
                MiniDato("Datos", ultimas[TipoConsulta.DATOS.name], TipoConsulta.DATOS, ahora, Modifier.weight(1f))
            }
            val toque = remember { MutableInteractionSource() }
            OutlinedButton(onClick = { consultar("saldo") }, enabled = enCurso == null, interactionSource = toque,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).rebote(toque)) {
                Text(if (enCurso == TipoConsulta.SALDO) "Consultando…" else "Consultar saldo")
            }
        }
    }
}

@Composable
private fun MiniDato(titulo: String, consulta: ConsultaGuardada?, tipo: TipoConsulta, ahora: Long, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val leido = consulta?.let { ParserUssd.parsear(tipo, it.respuesta) as? ResultadoParseo.Interpretado }?.saldos?.firstOrNull()
    Surface(color = c.surfaceContainerHigh, shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
            Text(titulo, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(leido?.cantidad?.texto() ?: if (consulta != null) "Ver respuesta" else "—",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.SemiBold)
            leido?.vence?.let { Text("vence el ${it.format(DateTimeFormatter.ofPattern("dd-MM"))}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            if (consulta != null) Text(antiguedad(consulta.fechaMs, ahora), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            if (consulta != null && leido == null) Text(consulta.respuesta, style = MaterialTheme.typography.bodySmall, maxLines = 4)
        }
    }
}

/* ---------- Accesos rápidos ---------- */

private sealed interface AccionAcceso {
    data class Consulta(val id: String) : AccionAcceso
    data class Marcar(val id: String) : AccionAcceso
    data class Ir(val pestana: Pestana) : AccionAcceso
}

private data class Acceso(val titulo: String, val detalle: String?, val icono: ImageVector, val accion: AccionAcceso)

private val ACCESOS = listOf(
    Acceso("Saldo", null, Iconos.Saldo, AccionAcceso.Consulta("saldo")),
    Acceso("Bono", null, Iconos.Bono, AccionAcceso.Consulta("bono")),
    Acceso("Datos", null, Iconos.Datos, AccionAcceso.Consulta("datos")),
    Acceso("Transferir", null, Iconos.Transferir, AccionAcceso.Ir(Pestana.MOVIL)),
    Acceso("Recargar", null, Iconos.Recargar, AccionAcceso.Ir(Pestana.MOVIL)),
    Acceso("Llamar", null, Iconos.Llamar, AccionAcceso.Marcar("")),
    Acceso("*99", "Cobro revertido", Iconos.Asterisco, AccionAcceso.Marcar("cobro_revertido")),
    Acceso("Número privado", "#31#", Iconos.Oculto, AccionAcceso.Marcar("numero_privado")),
    Acceso("Comprar", "Planes y bolsas", Iconos.Comprar, AccionAcceso.Ir(Pestana.COMPRAR)),
)

@Composable
private fun AccesosRapidos(modifier: Modifier = Modifier, alPulsar: (Acceso) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
        ACCESOS.chunked(3).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
                fila.forEach { a ->
                    val toque = remember { MutableInteractionSource() }
                    Surface(onClick = { alPulsar(a) }, shape = RoundedCornerShape(20.dp), color = c.surfaceContainer, interactionSource = toque,
                        modifier = Modifier.weight(1f).heightIn(min = 96.dp).rebote(toque)) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconoEnCaja(a.icono, c.primaryContainer, c.onPrimaryContainer, 40.dp)
                            Text(a.titulo, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                            if (a.detalle != null) Text(a.detalle, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

/* ---------- Nauta ---------- */

/** Solo si hay una sesión apuntada con el contador; si no, nada. */
@Composable
private fun TarjetaNauta(abrir: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val inicio = remember { ContadorSesion.inicio(contexto) } ?: return
    val c = MaterialTheme.colorScheme
    Bloque("Sesión Nauta abierta", Iconos.Wifi, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
            Text("Empezó ${antiguedad(inicio, System.currentTimeMillis())}. Recuerda cerrarla en la ventana oficial.",
                style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            OutlinedButton(onClick = abrir, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Iconos.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Ir a Nauta", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
