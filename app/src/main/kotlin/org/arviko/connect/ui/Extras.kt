package org.arviko.connect.ui

import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.SesionPasada
import org.arviko.connect.datos.antiguedad
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/* ---------- Modo sencillo (idea 9) ---------- */

@Composable
fun BotonesSencillos(saldo: () -> Unit, recargar: () -> Unit, cobroRevertido: () -> Unit, llamar: () -> Unit, ocupado: Boolean) {
    val filas = listOf(
        listOf(Triple("Ver saldo", Iconos.Saldo, saldo), Triple("Recargar", Iconos.Recargar, recargar)),
        listOf(Triple("Llamar con *99", Iconos.Asterisco, cobroRevertido), Triple("Llamar", Iconos.Llamar, llamar)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("modo-sencillo")) {
        filas.forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fila.forEach { (texto, icono, accion) ->
                    BotonGrande(texto, icono, if (texto == "Ver saldo") !ocupado else true, accion, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BotonGrande(texto: String, icono: ImageVector, activo: Boolean, alTocar: () -> Unit, modifier: Modifier) {
    Surface(onClick = alTocar, enabled = activo, shape = RoundedCornerShape(28.dp), color = AZUL_BOTON, contentColor = Color.White,
        modifier = modifier.heightIn(min = 140.dp).pulsable(activo)) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icono, null, modifier = Modifier.size(44.dp))
            Text(texto, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/* ---------- Próximos días (idea 10) ---------- */

data class Proximo(val titulo: String, val fecha: LocalDate, val datoDeMs: Long?)

private val QUE_VENCE = listOf(TipoConsulta.DATOS to "Vencen tus datos", TipoConsulta.VOZ to "Vencen tus minutos",
    TipoConsulta.SMS to "Vencen tus SMS", TipoConsulta.BONO to "Vence tu bono")

fun proximosDias(ultimas: Map<String, ConsultaGuardada>, recargaDesde: LocalDate?, hoy: LocalDate, dias: Long = 30): List<Proximo> {
    val lista = QUE_VENCE.mapNotNull { (tipo, titulo) ->
        val c = ultimas[tipo.name] ?: return@mapNotNull null
        principalDe(tipo, c.respuesta, c.fechaMs)?.vence?.let { Proximo(titulo, it, c.fechaMs) }
    } + listOfNotNull(
        ultimas[TipoConsulta.SALDO.name]?.let { c -> org.arviko.connect.datos.Alertas.lineaActivaHasta(c.respuesta)?.let { Proximo("Vence tu línea", it, c.fechaMs) } },
        recargaDesde?.let { Proximo("Ya puedes recargar", it, null) },
    )
    return lista.filter { !it.fecha.isBefore(hoy) && !it.fecha.isAfter(hoy.plusDays(dias)) }.sortedWith(compareBy({ it.fecha }, { it.titulo }))
}

internal fun cuandoTexto(fecha: LocalDate, hoy: LocalDate): String = when (val d = ChronoUnit.DAYS.between(hoy, fecha)) {
    0L -> "hoy"
    1L -> "mañana"
    else -> "en $d días · ${FECHA_CORTA.format(fecha)}"
}

@Composable
fun BloqueProximosDias(lista: List<Proximo>, hoy: LocalDate, ahora: Long, modifier: Modifier = Modifier) {
    if (lista.isEmpty()) return
    val c = MaterialTheme.colorScheme
    Bloque("Próximos días", Iconos.Reloj, modifier.testTag("proximos-dias")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            lista.take(5).forEach { p ->
                androidx.compose.foundation.layout.BoxWithConstraints {
                // La fecha, como mucho algo más de media fila: con letra muy grande dejaba el título en una columna de 3 letras.
                val anchoFecha = maxWidth * 0.55f
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Column(Modifier.weight(1f)) {
                        Text(p.titulo, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        p.datoDeMs?.let { Text("Dato de ${antiguedad(it, ahora)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                    }
                    Text(cuandoTexto(p.fecha, hoy), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = CIFRAS),
                        color = if (p.fecha == hoy) org.arviko.connect.core.designsystem.ConnectTheme.estado.aviso else c.primary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.padding(start = 12.dp).widthIn(max = anchoFecha))
                }
                }
            }
        }
    }
}

/* ---------- Tu mes en Connect (idea 11) ---------- */

data class ResumenMes(val mes: YearMonth, val consultas: Int, val compras: Int, val gastoCentimos: Long, val minutosNauta: Long) {
    val vacio get() = consultas == 0 && compras == 0 && minutosNauta == 0L
}

fun resumenMes(mes: YearMonth, consultas: List<ConsultaGuardada>, compras: List<CompraApuntada>, sesiones: List<SesionPasada>,
    zona: ZoneId = ZoneId.systemDefault()): ResumenMes {
    fun enMes(ms: Long) = YearMonth.from(Instant.ofEpochMilli(ms).atZone(zona)) == mes
    val delMes = compras.filter { enMes(it.fechaMs) }
    return ResumenMes(mes, consultas.count { enMes(it.fechaMs) }, delMes.size, delMes.sumOf { it.centimos },
        sesiones.filter { enMes(it.inicioMs) }.sumOf { it.minutos })
}

/** Se enseña los 3 primeros días del mes, hasta que se cierra. */
fun tocaResumen(hoy: LocalDate, visto: String?): Boolean = hoy.dayOfMonth <= 3 && visto != YearMonth.from(hoy).minusMonths(1).toString()

private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")

internal fun lineasResumen(r: ResumenMes, oculto: Boolean): List<String> = listOfNotNull(
    "${r.consultas} ${if (r.consultas == 1) "consulta" else "consultas"}",
    if (r.compras > 0) "${r.compras} ${if (r.compras == 1) "compra pedida" else "compras pedidas"}" +
        if (oculto) "" else " · ${cantidadTexto(r.gastoCentimos / 100.0)} CUP" else null,
    if (r.minutosNauta > 0) "${duracionTexto(r.minutosNauta)} en Nauta" else null,
)

@Composable
fun TarjetaTuMes(r: ResumenMes, oculto: Boolean, cerrar: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = modifier.fillMaxWidth().testTag("tu-mes"),
        border = bordeTarjeta()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                org.arviko.connect.core.designsystem.Mascota(org.arviko.connect.core.designsystem.EstadoMascota.ALEGRE, tamano = 40.dp)
                Text("Tu ${MESES[r.mes.monthValue - 1]} en Connect", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { heading() })
            }
            lineasResumen(r, oculto).forEach {
                Text("• $it", style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = CIFRAS))
            }
            Text("Solo cuenta lo que hiciste desde ARVIKO, en este teléfono.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            val contexto = androidx.compose.ui.platform.LocalContext.current
            val traje = org.arviko.connect.core.designsystem.LocalTraje.current
            val alcance = androidx.compose.runtime.rememberCoroutineScope()
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = {
                    alcance.launch {
                        val envio = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                compartirImagen(contexto, "tu-mes", imagenTuMes(r, traje, Expresiones.siguiente(contexto, "enviar", Expresiones.ALEGRIA)),
                                    "Mi ${MESES[r.mes.monthValue - 1]} en ARVIKO Connect", "Compartir con…")
                            }.getOrNull()
                        }
                        if (envio != null) {
                            org.arviko.connect.telefonia.abrirSeguro(contexto, envio, "No hay apps para compartir.")
                            org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.MENSAJERO)
                        }
                    }
                }, modifier = Modifier.heightIn(min = 48.dp).testTag("compartir-mes").pulsable()) { Text("Compartir") }
                TextButton(onClick = cerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cerrar") }
            }
        }
    }
}

/** Sin dinero ni números: solo cuántas cosas hiciste (se comparte fuera del teléfono). */
fun imagenTuMes(r: ResumenMes, traje: org.arviko.connect.core.designsystem.Traje, expresion: Expresion): android.graphics.Bitmap =
    tarjetaArviko(expresion, traje, "Mi ${MESES[r.mes.monthValue - 1]} en Connect", lineas = lineasResumen(r, oculto = true))
