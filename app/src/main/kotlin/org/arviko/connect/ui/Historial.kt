package org.arviko.connect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.datos.CompraApuntada
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.RecargaApuntada
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Lo gastado (compras hechas desde ARVIKO) y lo recargado (recargas apuntadas) en un mes, en céntimos. */
data class Mes(val mes: YearMonth, val compras: Long, val recargas: Long)

/** Los últimos [meses] meses, del más antiguo al actual, aunque estén vacíos. */
fun resumenMensual(compras: List<CompraApuntada>, recargas: List<RecargaApuntada>, hoy: LocalDate,
    zona: ZoneId = ZoneId.systemDefault(), meses: Int = 6): List<Mes> {
    val actual = YearMonth.from(hoy)
    return (meses - 1 downTo 0).map { atras ->
        val m = actual.minusMonths(atras.toLong())
        Mes(m,
            compras.filter { YearMonth.from(Instant.ofEpochMilli(it.fechaMs).atZone(zona)) == m }.sumOf { it.centimos },
            recargas.filter { YearMonth.from(LocalDate.ofEpochDay(it.diaEpoca)) == m }.sumOf { it.importeCup * 100 })
    }
}

/** Una línea del historial: qué pasó, cuándo y cuánto. */
data class Evento(val ms: Long, val titulo: String, val detalle: String, val tipo: TipoEvento, val planId: String? = null)

enum class TipoEvento { CONSULTA, COMPRA, RECARGA, TRANSFERENCIA }

/** Periodo del registro de gastos. */
enum class Periodo(val titulo: String, val meses: Long) { MES("Este mes", 0), TRES("3 meses", 2), SEIS("6 meses", 5) }

/** Totales por tipo (en céntimos) desde el inicio del periodo; solo los que tienen algo. */
fun totalesPorTipo(compras: List<CompraApuntada>, recargas: List<RecargaApuntada>, periodo: Periodo, hoy: LocalDate,
    zona: ZoneId = ZoneId.systemDefault()): List<Pair<String, Long>> {
    val desde = YearMonth.from(hoy).minusMonths(periodo.meses).atDay(1)
    val desdeMs = desde.atStartOfDay(zona).toInstant().toEpochMilli()
    val categorias = org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes.associate { it.id to it.categoria }
    val porTipo = linkedMapOf<String, Long>()
    compras.filter { it.fechaMs >= desdeMs }.forEach { c ->
        val tipo = if (c.productoId == TRANSFERENCIA) "Transferencias" else when (categorias[c.productoId]) {
            org.arviko.connect.core.catalog.CategoriaPlan.COMBINADO -> "Combinados"
            org.arviko.connect.core.catalog.CategoriaPlan.DATOS, org.arviko.connect.core.catalog.CategoriaPlan.TODUS -> "Datos"
            org.arviko.connect.core.catalog.CategoriaPlan.VOZ -> "Minutos"
            org.arviko.connect.core.catalog.CategoriaPlan.SMS -> "SMS"
            else -> "Otros"
        }
        porTipo[tipo] = (porTipo[tipo] ?: 0) + c.centimos
    }
    val rec = recargas.filter { !LocalDate.ofEpochDay(it.diaEpoca).isBefore(desde) }.sumOf { it.importeCup * 100 }
    if (rec > 0) porTipo["Recargas"] = rec
    return porTipo.toList()
}

fun eventos(consultas: List<ConsultaGuardada>, compras: List<CompraApuntada>, recargas: List<RecargaApuntada>,
    zona: ZoneId = ZoneId.systemDefault(), max: Int = 30): List<Evento> = buildList {
    consultas.filter { it.tipo == TipoConsulta.SALDO.name }.forEach { c ->
        val d = principalDe(TipoConsulta.SALDO, c.respuesta)?.cantidad as? Cantidad.Dinero
        add(Evento(c.fechaMs, "Consulta de saldo", d?.let { "${cup(it.centimos)} CUP" } ?: "Ver respuesta en Móvil", TipoEvento.CONSULTA))
    }
    compras.forEach {
        if (it.productoId == TRANSFERENCIA) add(Evento(it.fechaMs, it.nombre.replaceFirst("Transferencia", "Transferencia pedida"), "${cup(it.centimos)} CUP", TipoEvento.TRANSFERENCIA))
        else add(Evento(it.fechaMs, "Pedido: ${it.nombre}", "${cup(it.centimos)} CUP", TipoEvento.COMPRA, planId = it.productoId))
    }
    recargas.forEach {
        add(Evento(LocalDate.ofEpochDay(it.diaEpoca).atTime(12, 0).atZone(zona).toInstant().toEpochMilli(),
            "Recarga apuntada", "+${it.importeCup} CUP", TipoEvento.RECARGA))
    }
}.sortedByDescending { it.ms }.take(max)

/**
 * Mejora 10: consejo del mes. Solo con planes de datos pedidos este mes y precios comprobados del catálogo:
 * si con lo pedido alcanzaba para un plan de 30 días o más con más datos, se dice. Si no, nada.
 */
fun consejoDelMes(compras: List<CompraApuntada>, planes: List<org.arviko.connect.core.catalog.Plan>, hoy: LocalDate,
    zona: ZoneId = ZoneId.systemDefault()): String? {
    val verificados = planes.filter { it.verificado && it.moneda == org.arviko.connect.core.model.Moneda.CUP && it.contenido.datosMb != null }
    val porId = verificados.associateBy { it.id }
    val mes = YearMonth.from(hoy)
    val delMes = compras.filter { YearMonth.from(java.time.Instant.ofEpochMilli(it.fechaMs).atZone(zona)) == mes }
        .mapNotNull { c -> porId[c.productoId]?.let { c to it } }
    if (delMes.size < 2) return null
    val total = delMes.sumOf { it.first.centimos }
    val mb = delMes.sumOf { it.second.contenido.datosMb ?: 0 }
    val mejor = verificados.filter { (it.vigenciaDias ?: 0) >= 30 && (it.contenido.datosMb ?: 0) > mb && Math.round(it.precio * 100) <= total }
        .minByOrNull { it.precio } ?: return null
    return "Este mes pediste ${delMes.size} planes de datos por ${cup(total)} CUP. «${mejor.nombre}» cuesta " +
        "${precioTexto(mejor.precio)} CUP, trae más datos y dura ${mejor.vigenciaDias} días."
}

internal fun cup(centimos: Long): String =
    if (centimos % 100 == 0L) (centimos / 100).toString() else "%d,%02d".format(centimos / 100, centimos % 100)

/** Historial: gráfico de los últimos 6 meses (compras y recargas) y lo último que pasó. */
@Composable
fun Historial(modifier: Modifier = Modifier) {
    val t = LocalTelefonia.current
    val consultas = t?.historial()?.value.orEmpty()
    val compras = t?.compras()?.value.orEmpty()
    val recargas = t?.recargas()?.value.orEmpty()
    val meses = resumenMensual(compras, recargas, LocalDate.now())
    val lista = eventos(consultas, compras, recargas)
    val c = MaterialTheme.colorScheme
    val colorCompras = c.primary
    val colorRecargas = ConnectTheme.estado.bien

    // El título lo pone la sección desplegable de Más.
    Bloque("", null, modifier) {
        LineaSim(t?.sim, (t?.sims?.size ?: 0) > 1, Modifier.padding(bottom = 6.dp))
        if (lista.isEmpty()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                org.arviko.connect.core.designsystem.Mascota(org.arviko.connect.core.designsystem.EstadoMascota.VACIO, tamano = 72.dp)
                Text("Aún no hay nada. Aquí verás tus compras desde ARVIKO, las recargas que apuntes y tus consultas de saldo.",
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            return@Bloque
        }
        val tope = meses.maxOf { maxOf(it.compras, it.recargas) }.coerceAtLeast(1)
        val formatoMes = { m: YearMonth -> m.month.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("es")).trimEnd('.') }
        val descripcion = meses.joinToString("; ") { "${formatoMes(it.mes)}: compras ${cup(it.compras)} CUP, recargas ${cup(it.recargas)} CUP" }
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 8.dp).semantics { contentDescription = "Gráfico por mes. $descripcion" }) {
            val ancho = size.width / meses.size
            val barra = ancho * 0.28f
            meses.forEachIndexed { i, m ->
                val x = i * ancho + ancho / 2
                listOf(m.compras to colorCompras, m.recargas to colorRecargas).forEachIndexed { j, (v, color) ->
                    val alto = (v.toFloat() / tope) * size.height
                    val izq = x - barra - 2f + j * (barra + 4f)
                    drawRoundRect(color.copy(alpha = if (v == 0L) 0.15f else 1f), Offset(izq, size.height - alto.coerceAtLeast(4f)),
                        Size(barra, alto.coerceAtLeast(4f)), CornerRadius(6f, 6f))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            meses.forEach { m ->
                Text(formatoMes(m.mes), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 6.dp)) {
            Leyenda(colorCompras, "Pedidos ${cup(meses.last().compras)} CUP")
            Leyenda(colorRecargas, "Recargas ${cup(meses.last().recargas)} CUP")
        }
        Text("Este mes. Solo cuenta lo que pasa por ARVIKO.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = c.outlineVariant)
        var periodo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(Periodo.MES) }
        Text("En qué se va tu saldo", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Periodo.entries.forEach { p ->
                androidx.compose.material3.FilterChip(selected = p == periodo, onClick = { periodo = p }, label = { Text(p.titulo) },
                    modifier = Modifier.heightIn(min = 48.dp).pulsable())
            }
        }
        val totales = totalesPorTipo(compras, recargas, periodo, LocalDate.now())
        if (totales.isEmpty()) Text("Nada en este periodo.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        totales.forEach { (tipo, cent) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(tipo, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${cup(cent)} CUP", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        val gastado = totales.filter { it.first != "Recargas" }.sumOf { it.second }
        if (gastado > 0) Text("Total pedido: ${cup(gastado)} CUP", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        val planesCatalogo = androidx.compose.runtime.remember { org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes }
        consejoDelMes(compras, planesCatalogo, LocalDate.now())?.let { consejo ->
            androidx.compose.material3.Surface(color = c.secondaryContainer, contentColor = c.onSecondaryContainer,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Consejo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(consejo, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Compras y transferencias se apuntan al enviarlas a ETECSA. Si no confirmaste allí o ETECSA no lo aceptó, no se cobró: mira el SMS de ETECSA.",
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = c.outlineVariant)
        val fecha = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("es"))
        val soloDia = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))
        // «Repetir compra»: abre la misma confirmación de ARVIKO y luego el «Marque 1» de ETECSA. Nunca compra solo.
        var repetir by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        repetir?.let { DialogoComprarPlan(it) { repetir = null } }
        val comprables = androidx.compose.runtime.remember {
            org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes.filter(::seCompraAqui).map { it.id }.toSet()
        }
        var verTodo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        (if (verTodo) lista else lista.take(10)).forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).aparecer(i), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.titulo, style = MaterialTheme.typography.bodyMedium)
                    Text((if (e.tipo == TipoEvento.RECARGA) soloDia else fecha).format(Instant.ofEpochMilli(e.ms).atZone(ZoneId.systemDefault())), style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(e.detalle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = when (e.tipo) {
                        TipoEvento.COMPRA, TipoEvento.TRANSFERENCIA -> c.primary
                        TipoEvento.RECARGA -> colorRecargas
                        TipoEvento.CONSULTA -> c.onSurface
                    })
                    if (e.planId != null && e.planId in comprables) androidx.compose.material3.TextButton(onClick = { repetir = e.planId },
                        modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Repetir compra") }
                }
            }
        }
        if (lista.size > 10) androidx.compose.material3.TextButton(onClick = { verTodo = !verTodo }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) {
            Text(if (verTodo) "Ver menos" else "Ver todo (${lista.size})")
        }
    }
}

@Composable
private fun Leyenda(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(texto, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp))
    }
}
