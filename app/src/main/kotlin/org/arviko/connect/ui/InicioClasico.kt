package org.arviko.connect.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Marca
import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.core.parser.Recarga
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.antiguedad
import java.time.LocalDate

private val FONDO_HERO = Brush.linearGradient(listOf(Color(0xFF1A7BFF), Color(0xFF0A5BD6), Color(0xFF062A86)),
    start = Offset(0f, 0f), end = Offset(900f, 1500f))
private val TINTA_SUAVE = Color(0xFFD6E4FF)
private val COLOR_DATOS = Color(0xFF8FB8FF)

fun saludoDeLaHora(hora: Int) = when (hora) {
    in 5..11 -> "Buenos días"
    in 12..19 -> "Buenas tardes"
    else -> "Buenas noches"
}

@Composable
internal fun HeroClasico(
    ultimas: Map<String, ConsultaGuardada>,
    apuntadas: List<org.arviko.connect.datos.RecargaApuntada>,
    compras: List<org.arviko.connect.datos.CompraApuntada>,
    enCurso: TipoConsulta?,
    fiesta: Int,
    consultar: (TipoConsulta) -> Unit,
    verSaldo: () -> Unit,
    verDetalle: () -> Unit,
    actualizar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contexto = LocalContext.current
    val t = LocalTelefonia.current
    val ahora = System.currentTimeMillis()
    val saldo = ultimas[TipoConsulta.SALDO.name]
    val bono = ultimas[TipoConsulta.BONO.name]
    val planes = remember { org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes }
    @Suppress("UNUSED_VARIABLE") val vp = org.arviko.connect.datos.Preferencias.version
    val oculto = org.arviko.connect.datos.Preferencias.ocultarMontos(contexto)
    val umbral = remember { org.arviko.connect.datos.Alertas.umbralCup(contexto) }
    val valor = principalDe(TipoConsulta.SALDO, saldo?.respuesta)?.cantidad
    val recarga = estadoRecarga(ultimas[TipoConsulta.PROXIMA_RECARGA.name]?.respuesta,
        apuntadas.map { Recarga(LocalDate.ofEpochDay(it.diaEpoca), it.importeCup) }, LocalDate.now())
    val brillar = remember { !brilloSaldoHecho }
    androidx.compose.runtime.SideEffect { brilloSaldoHecho = true }
    val libre = enCurso == null

    Box(modifier.fillMaxWidth().clip(FORMA_LISTA).background(FONDO_HERO)
        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)), FORMA_LISTA)
        .drawBehind {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent), center = Offset(size.width * 0.15f, 0f),
                radius = size.width * 0.8f), radius = size.width * 0.8f, center = Offset(size.width * 0.15f, 0f))
        }.brilloQueCruza(brillar)) {
        DestellosPixel(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    enCurso != null -> "Preguntando a ETECSA…"
                    saldo != null -> "Saldo principal · " + antiguedad(saldo.fechaMs, ahora)
                    else -> "Saldo principal"
                }, style = MaterialTheme.typography.titleSmall, color = TINTA_SUAVE, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                IconoHero(if (oculto) Iconos.Oculto else Iconos.Ojo, if (oculto) "Mostrar cantidades" else "Ocultar cantidades", true, Modifier.testTag("ojo")) {
                    org.arviko.connect.datos.Preferencias.ponerOcultarMontos(contexto, !oculto)
                }
                IconoHero(Iconos.Recargar, "Actualizar saldo, bono y datos", libre && t != null, cargando = t?.enCurso != null, alTocar = actualizar)
            }
            Row(Modifier.fillMaxWidth().testTag("saldo").clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Ver detalle", onClick = verDetalle),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    when {
                        valor is Cantidad.Dinero -> CifraGrande(valor, oculto)
                        enCurso != null -> Destello(Modifier.padding(vertical = 10.dp).width(160.dp).height(36.dp), claro = true)
                        else -> Column(Modifier.padding(vertical = 6.dp)) {
                            Text("Toca para consultar tu saldo", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("ARVIKO le pregunta a ETECSA con tu SIM.", style = MaterialTheme.typography.bodySmall, color = TINTA_SUAVE)
                        }
                    }
                    LineaBono(bono, oculto)
                    if (!oculto && animoSaldo(saldo?.respuesta, umbral) == Animo.PREOCUPADO) {
                        Text("Te queda poco saldo (menos de $umbral CUP)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                            color = Marca.Oro, modifier = Modifier.padding(top = 2.dp))
                    }
                    LocalTelefonia.current?.paso?.takeIf { it > 0 }?.let { PasosConsulta(it) }
                }
                MascotaHero(t, saldo?.respuesta)
            }
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.18f)))
            Row(Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Triple("Datos", TipoConsulta.DATOS, COLOR_DATOS), Triple("Minutos", TipoConsulta.VOZ, Marca.Cian),
                    Triple("SMS", TipoConsulta.SMS, Marca.Oro)).forEach { (titulo, tipo, color) ->
                    val (p, consulta) = recursoDe(tipo, saldo, ultimas[tipo.name])
                    val texto = when {
                        p?.cantidad != null -> p.cantidad.texto()
                        consulta == null -> "Sin datos"
                        tipo == TipoConsulta.DATOS -> "0 MB"
                        else -> "Sin plan"
                    }
                    val queda = fraccionQueda(tipo, p?.cantidad, compras, apuntadas, planes)
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(role = androidx.compose.ui.semantics.Role.Button,
                        onClickLabel = "Ver detalle", onClick = verDetalle).padding(bottom = 4.dp).semantics(mergeDescendants = true) {}) {
                        Text(titulo, style = MaterialTheme.typography.labelMedium, color = TINTA_SUAVE, maxLines = 1)
                        Text(texto, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), color = Color.White,
                            fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                            modifier = Modifier.padding(top = 1.dp),
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp,
                                maxFontSize = MaterialTheme.typography.titleSmall.fontSize, stepSize = 0.5.sp))
                        BarraHero(queda ?: if (p?.cantidad != null && texto != "0 MB") 1f else 0f, color, Modifier.padding(top = 5.dp))
                    }
                }
            }
            bolsaVigente(ultimas[TipoConsulta.DATOS.name], ahora)?.let { BolsaHero(it) }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonHero("Saldo", Iconos.Saldo, libre, Modifier.weight(1f), verSaldo)
                BotonHero("Bono", Iconos.Bono, libre, Modifier.weight(1f)) { consultar(TipoConsulta.BONO) }
                BotonHero("Recarga", Iconos.Recargar, libre, Modifier.weight(1f)) { consultar(TipoConsulta.PROXIMA_RECARGA) }
            }
            FranjaHero(recarga, libre) { consultar(TipoConsulta.PROXIMA_RECARGA) }
        }
        ConfetiPixel(fiesta, Modifier.matchParentSize())
    }
}

@Composable
private fun BolsaHero(b: org.arviko.connect.core.parser.BolsaDiaria) {
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color.White.copy(alpha = 0.10f))
        .padding(horizontal = 12.dp, vertical = 6.dp).testTag("bolsa-diaria").semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically) {
        Text("Bolsa Diaria", style = MaterialTheme.typography.labelLarge, color = TINTA_SUAVE, modifier = Modifier.weight(1f))
        Text(Cantidad.Datos(b.bytes).texto(), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), color = Color.White,
            fontWeight = FontWeight.Bold, maxLines = 1)
        val detalle = if (!b.activa) "sin empezar" else b.horas?.let { "$it h" }
        detalle?.let { Text(" · $it", style = MaterialTheme.typography.labelMedium, color = TINTA_SUAVE, maxLines = 1) }
    }
}

@Composable
private fun CifraGrande(valor: Cantidad.Dinero, oculto: Boolean) {
    val estilo = MaterialTheme.typography.displayMedium.copy(color = Color.White, fontFeatureSettings = CIFRAS, fontSize = 40.sp, lineHeight = 46.sp)
    Row(verticalAlignment = Alignment.Bottom) {
        if (oculto) Text(org.arviko.connect.datos.MONTO_OCULTO, style = estilo, modifier = Modifier.semantics { contentDescription = "Saldo oculto" })
        else CifraAnimada(cantidadTexto(valor.centimos / 100.0), estilo, FontWeight.ExtraBold, maxLines = 1)
        Text(" ${valor.moneda}", style = MaterialTheme.typography.titleMedium, color = TINTA_SUAVE, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 10.dp))
    }
}

@Composable
private fun LineaBono(bono: ConsultaGuardada?, oculto: Boolean) {
    if (bono == null) return
    val valor = principalDe(TipoConsulta.BONO, bono.respuesta)?.cantidad
    val cuanto = if (oculto && valor is Cantidad.Dinero) "${org.arviko.connect.datos.MONTO_OCULTO} ${valor.moneda}" else valor?.texto() ?: "ver aviso"
    val vence = principalDe(TipoConsulta.BONO, bono.respuesta, bono.fechaMs)?.vence?.let { "vence ${FECHA_CORTA.format(it)}" }
    Text(listOfNotNull("Bono $cuanto", vence).joinToString(" · "), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS),
        color = TINTA_SUAVE, modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun MascotaHero(t: Telefonia?, respuestaSaldo: String?) {
    val reposo = caraSaldo(respuestaSaldo)
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        MascotaEntrada(t?.mascota ?: reposo, 58.dp) { e: EstadoMascota -> ArvikoTocable(e, 58.dp, reaccionar = t?.mascota == null) }
    }
}

@Composable
private fun IconoHero(icono: ImageVector, descripcion: String, activo: Boolean, modifier: Modifier = Modifier, cargando: Boolean = false, alTocar: () -> Unit) {
    IconButton(onClick = alTocar, enabled = activo || cargando, modifier = modifier.size(44.dp)
        .semantics { contentDescription = descripcion }.pulsable(activo)) {
        if (cargando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        else Icon(icono, null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun BarraHero(fraccion: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).drawBehind {
        val radio = androidx.compose.ui.geometry.CornerRadius(size.height / 2f)
        drawRoundRect(Color.White.copy(alpha = 0.2f), cornerRadius = radio)
        val ancho = size.width * fraccion.coerceIn(0f, 1f)
        if (ancho > 0f) drawRoundRect(color, size = Size(maxOf(ancho, size.height), size.height), cornerRadius = radio)
    })
}

@Composable
private fun BotonHero(texto: String, icono: ImageVector, activo: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val forma = MaterialTheme.shapes.medium
    Row(modifier.heightIn(min = 48.dp).clip(forma).background(Color.White.copy(alpha = if (activo) 0.12f else 0.06f))
        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)), forma)
        .clickable(enabled = activo, role = androidx.compose.ui.semantics.Role.Button, onClick = alTocar).pulsable(activo)
        .semantics { contentDescription = "Consultar ${texto.lowercase()}" }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(icono, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(texto, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(start = 8.dp),
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp,
                maxFontSize = MaterialTheme.typography.titleSmall.fontSize, stepSize = 0.5.sp))
    }
}

@Composable
private fun FranjaHero(estado: EstadoRecarga?, activo: Boolean, consultar: () -> Unit) {
    val (texto, tono) = textoFranjaRecarga(estado, LocalDate.now())
    val forma = MaterialTheme.shapes.medium
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(forma).background(Color(0xFF031A5C).copy(alpha = 0.55f)).testTag("franja-recarga")
        .clickable(enabled = activo, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Consultar fecha de recarga", onClick = consultar)
        .semantics(mergeDescendants = true) {}.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Iconos.Reloj, null, tint = if (tono == TonoRecarga.ESPERA) Marca.Oro else Marca.Cian, modifier = Modifier.size(22.dp))
        Text(texto, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = CIFRAS), color = Color.White,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
internal fun AccesosClasicos(abrir: (String) -> Unit, irA: (Pestana) -> Unit, editar: () -> Unit, modifier: Modifier = Modifier) {
    val e = ConnectTheme.espaciado
    val letra = androidx.compose.ui.platform.LocalDensity.current.fontScale
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(e.s)) {
        TituloLista("Accesos rápidos", accion = "Editar", alTocar = editar)
        val principales: @Composable (Modifier) -> Unit = { m ->
            AccesoAncho("Transferir saldo", "A otro número Cubacel", Iconos.Transferir, m) { abrir("transferir") }
            AccesoAncho("Recargar", "Con el código de la tarjeta", Iconos.Recargar, m) { abrir("recargar") }
        }
        if (letra >= 1.5f) Column(verticalArrangement = Arrangement.spacedBy(e.s)) { principales(Modifier.fillMaxWidth()) }
        else Row(horizontalArrangement = Arrangement.spacedBy(e.s)) { principales(Modifier.weight(1f)) }
        // Con letra grande cinco accesos en fila partían las palabras a media sílaba.
        val porFila = when { letra >= 1.8f -> 2; letra >= 1.25f -> 3; else -> 5 }
        TarjetaPlana {
            listOf(Triple("Planes", Iconos.Comprar) { irA(Pestana.COMPRAR) }, Triple("Nauta", Iconos.Wifi) { irA(Pestana.NAUTA) },
                Triple("Llamadas", Iconos.Llamar) { abrir("llamadas") }, Triple("Adelanto", Iconos.Saldo) { abrir("adelanto") },
                Triple("Pedir saldo", Iconos.Mensaje) { abrir("pedir") }).chunked(porFila).forEach { fila ->
                Row(Modifier.fillMaxWidth()) {
                    fila.forEach { (titulo, icono, accion) -> AccesoChico(titulo, icono, Modifier.weight(1f), accion) }
                    repeat(porFila - fila.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TarjetaPlana(contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(FORMA_LISTA).background(c.surfaceContainer)
        .then(bordeTarjeta()?.let { Modifier.border(it, FORMA_LISTA) } ?: Modifier).padding(vertical = 2.dp), content = contenido)
}

@Composable
private fun AccesoAncho(titulo: String, detalle: String, icono: ImageVector, modifier: Modifier, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.heightIn(min = 56.dp).clip(FORMA_LISTA).background(c.surfaceContainer)
        .then(bordeTarjeta()?.let { Modifier.border(it, FORMA_LISTA) } ?: Modifier)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = alTocar).pulsable().padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icono, null, tint = acentoCian(), modifier = Modifier.padding(end = 10.dp).size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun AccesoChico(titulo: String, icono: ImageVector, modifier: Modifier, alTocar: () -> Unit) {
    Column(modifier.heightIn(min = 64.dp).clip(MaterialTheme.shapes.medium)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = alTocar).pulsable().padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icono, null, tint = acentoCian(), modifier = Modifier.size(24.dp))
        Text(titulo, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun acentoCian(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.2f) Marca.Cian.copy(alpha = 0.9f) else Color(0xFF0A5BD6)

/**
 * Cielo de fondo de Inicio: puntitos y crucecitas fijos, sin animar. Solo en la franja de la cabecera (a la derecha del título)
 * y en los márgenes laterales: nunca debajo de un texto o un botón.
 */
fun Modifier.estrellasDeFondo(oscuro: Boolean, bajoBarra: Float, margen: Float): Modifier = drawBehind {
    val azar = java.util.Random(7)
    val base = if (oscuro) listOf(Color.White, Marca.Cian, Marca.AzulClaro) else listOf(Color(0xFF0A5BD6), Marca.AzulClaro)
    val densidad = density
    val franja = 52f * densidad
    repeat(46) { i ->
        val enCabecera = i % 2 == 0
        val x = if (enCabecera) size.width * (0.62f + azar.nextFloat() * 0.36f) else azar.nextFloat() * (margen - 4f * densidad).coerceAtLeast(1f) +
            (if (azar.nextBoolean()) 0f else size.width - margen + 2f * densidad)
        val y = if (enCabecera) bajoBarra + azar.nextFloat() * franja else azar.nextFloat() * size.height * 0.45f
        val color = base[azar.nextInt(base.size)].copy(alpha = (if (oscuro) 0.35f else 0.22f) + azar.nextFloat() * 0.45f)
        val lado = (1f + azar.nextFloat() * 1.4f) * densidad
        if (i % 7 == 0) {
            drawRect(color, Offset(x - lado * 1.5f, y), Size(lado * 3f, lado))
            drawRect(color, Offset(x, y - lado * 1.5f), Size(lado, lado * 3f))
        } else drawRect(color, Offset(x, y), Size(lado, lado))
    }
}
