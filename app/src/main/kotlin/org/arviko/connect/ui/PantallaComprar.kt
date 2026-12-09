package org.arviko.connect.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import org.arviko.connect.core.catalog.Contratable
import org.arviko.connect.core.catalog.FlujoCompra
import org.arviko.connect.core.catalog.GrupoServicio
import org.arviko.connect.core.catalog.PasoCompra
import org.arviko.connect.core.catalog.Servicio
import org.arviko.connect.core.catalog.contratable
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.sinAnimaciones
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.catalog.Canal
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.catalog.CategoriaPlan
import org.arviko.connect.core.catalog.Contenido
import org.arviko.connect.core.catalog.Plan
import org.arviko.connect.core.designsystem.CIFRAS
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Mascota

/** Filtros de la pantalla Comprar. */
enum class FiltroPlan(val titulo: String, val categorias: Set<CategoriaPlan>) {
    TODOS("Todos", CategoriaPlan.entries.toSet()),
    DATOS("Datos", setOf(CategoriaPlan.DATOS, CategoriaPlan.TODUS)),
    VOZ("Voz", setOf(CategoriaPlan.VOZ)),
    SMS("SMS", setOf(CategoriaPlan.SMS)),
    COMBINADOS("Combinados", setOf(CategoriaPlan.COMBINADO)),
    EXTRA("Extra", setOf(CategoriaPlan.EXTRA)),
    HOGAR("Hogar", setOf(CategoriaPlan.HOGAR, CategoriaPlan.NAUTA_PLUS)),
    SERVICIOS("Plan Amigo y más", emptySet()),
}

/** Nombre del canal oficial, solo en texto (sin logos). */
fun Canal.texto(): String = when (this) {
    Canal.USSD_133 -> "*133#"
    Canal.TRANSFERMOVIL -> "Transfermóvil"
    Canal.MITRANSFER -> "MiTransfer"
    Canal.ENZONA -> "EnZona"
    Canal.SERVICIOS_EN_LINEA -> "Servicios en Línea"
    Canal.PORTAL_NAUTA -> "Portal Nauta"
    Canal.OFICINA_COMERCIAL -> "Oficina comercial"
}

/** «2 GB · 15 min · 20 SMS». */
fun Contenido.resumen(): List<String> = buildList {
    datosMb?.let { add(if (it >= 1024) "${formatoGb(it)} GB" else "$it MB") }
    datosNacionalesMb?.let { add("${if (it >= 1024) "${formatoGb(it)} GB" else "$it MB"} nacionales") }
    vozMin?.let { add("$it min") }
    sms?.let { add("$it SMS") }
    horas?.let { add("$it h") }
    velocidadMbps?.let { add("${if (it % 1.0 == 0.0) it.toInt().toString() else it.toString().replace('.', ',')} Mbps") }
}

private fun formatoGb(mb: Long): String {
    val gb = mb / 1024.0
    return if (gb % 1.0 == 0.0) gb.toInt().toString() else "%.1f".format(gb).replace('.', ',')
}

/** Precio con coma decimal solo si hace falta: «120», «4,50». */
fun precioTexto(p: Double): String = if (p % 1.0 == 0.0) p.toLong().toString() else "%.2f".format(p).replace('.', ',')

/** «2026-12-08» → «08-12-2026». */
fun fechaCorta(iso: String): String = iso.split("-").reversed().joinToString("-")

@Composable
fun PantallaComprar(relleno: PaddingValues, modifier: Modifier = Modifier) {
    val catalogo = remember { CargadorCatalogo.incluido() }
    var filtro by rememberSaveable { mutableStateOf(FiltroPlan.TODOS) }
    var elegido by rememberSaveable { mutableStateOf<String?>(null) }
    val t = LocalTelefonia.current
    val ranura = t?.sim?.ranura ?: 1
    var abierto by remember { mutableStateOf<Contratable?>(null) }
    val planes = remember(filtro) { catalogo.planes.filter { it.categoria in filtro.categorias } }
    val servicios = remember(filtro) { if (filtro == FiltroPlan.TODOS || filtro == FiltroPlan.SERVICIOS) catalogo.servicios else emptyList() }
    val porId = remember { (catalogo.planes.map { it.contratable() } + catalogo.servicios.map { it.contratable() }).associateBy { it.id } }
    val seleccion = elegido?.let(porId::get)
    val e = ConnectTheme.espaciado
    val c = MaterialTheme.colorScheme

    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(
            start = relleno.calculateStartPadding(LayoutDirection.Ltr), end = relleno.calculateEndPadding(LayoutDirection.Ltr),
            top = relleno.calculateTopPadding(), bottom = relleno.calculateBottomPadding() + if (seleccion != null) 88.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(e.s)) {
            item { Column {
                Encabezado("Comprar planes", subtitulo = "Revisado el ${fechaCorta(catalogo.revisado)}")
                Text("Elige un plan y pulsa «Contratar». ETECSA te preguntará «Marque 1 para confirmar»: solo se compra si confirmas tú.",
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                if (t != null) Column(Modifier.padding(top = e.s)) { ElegirSim(t) }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = e.s), horizontalArrangement = Arrangement.spacedBy(e.s)) {
                    FiltroPlan.entries.forEach { f ->
                        FilterChip(selected = f == filtro, onClick = { filtro = f }, label = { Text(f.titulo) },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            } }
            if (planes.isEmpty() && servicios.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(e.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                    Mascota(EstadoMascota.VACIO, tamano = 96.dp)
                    Text("No hay planes de este tipo en el catálogo.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            var indice = 0
            planes.groupBy { it.categoria }.forEach { (categoria, lista) ->
                item(key = "t-$categoria") { TituloSeccion(categoria.titulo()) }
                val base = indice; indice += lista.size
                itemsIndexed(lista, key = { _, p -> p.id }) { i, plan ->
                    TarjetaPlan(plan, plan.id == elegido, { elegido = if (elegido == plan.id) null else plan.id }, Modifier.aparecer(base + i))
                }
            }
            servicios.groupBy { it.grupo }.forEach { (grupo, lista) ->
                item(key = "t-$grupo") { TituloSeccion(grupo.titulo(), grupo.explicacion()) }
                items(lista, key = { it.id }) { s ->
                    TarjetaServicio(s, s.id == elegido, { elegido = if (elegido == s.id) null else s.id })
                }
            }
        }

        // Barra de «Contratar»: aparece al elegir algo, encima de la barra de pestañas.
        val quieta = sinAnimaciones()
        AnimatedVisibility(seleccion != null, Modifier.align(Alignment.BottomCenter),
            enter = if (quieta) EnterTransition.None else slideInVertically { it } + fadeIn(),
            exit = if (quieta) ExitTransition.None else slideOutVertically { it } + fadeOut()) {
            val actual = seleccion ?: return@AnimatedVisibility
            Surface(color = c.surfaceContainerHighest, shape = RoundedCornerShape(24.dp), shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth().padding(start = e.l, end = e.l, bottom = relleno.calculateBottomPadding())) {
                Row(Modifier.padding(horizontal = e.l, vertical = e.s), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(actual.nombre, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(actual.precio?.let { "${precioTexto(it)} CUP" + if (actual.precioPorConfirmar) " · por confirmar" else "" }
                            ?: "SIM $ranura", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    val toque = remember { MutableInteractionSource() }
                    Button(onClick = { abierto = actual }, interactionSource = toque, modifier = Modifier.heightIn(min = 48.dp).rebote(toque)) {
                        Text("Contratar")
                    }
                }
            }
        }
    }

    abierto?.let { cosa ->
        DialogoDe(cosa, ranura) { abierto = null }
    }
}

/** Resumen de compra de un plan por su id (también desde un favorito de Inicio). */
@Composable
fun DialogoComprarPlan(planId: String, alCerrar: () -> Unit) {
    val catalogo = remember { CargadorCatalogo.incluido() }
    val cosa = remember(planId) { catalogo.planes.firstOrNull { it.id == planId }?.contratable() }
    if (cosa == null) { androidx.compose.runtime.LaunchedEffect(planId) { alCerrar() }; return }
    DialogoDe(cosa, LocalTelefonia.current?.sim?.ranura ?: 1, alCerrar)
}

@Composable
private fun DialogoDe(cosa: Contratable, ranura: Int, alCerrar: () -> Unit) {
    val catalogo = remember { CargadorCatalogo.incluido() }
    run {
        val categoria = catalogo.planes.firstOrNull { it.id == cosa.id }?.categoria
        val info = catalogo.infoPlanes.filter { categoria != null && categoria in it.categorias }.map { it.texto }
        DialogoContratar(cosa, ranura, FlujoCompra.primerPaso(cosa), info, alCerrar)
    }
}

/** Estrella para fijar o quitar un favorito. */
@Composable
fun BotonFavorito(id: String, nombre: String) {
    val c = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = Favoritos.version
    val fijado = Favoritos.contiene(c, id)
    androidx.compose.material3.IconToggleButton(checked = fijado, onCheckedChange = { Favoritos.alternar(c, id) },
        modifier = Modifier.semantics { contentDescription = if (fijado) "Quitar $nombre de favoritos" else "Añadir $nombre a favoritos" }) {
        androidx.compose.material3.Icon(Iconos.Estrella, contentDescription = null,
            tint = if (fijado) ConnectTheme.estado.aviso else MaterialTheme.colorScheme.outline)
    }
}

fun CategoriaPlan.titulo(): String = when (this) {
    CategoriaPlan.COMBINADO -> "Combinados"
    CategoriaPlan.DATOS -> "Datos (todas las redes)"
    CategoriaPlan.TODUS -> "Mensajería"
    CategoriaPlan.VOZ -> "Minutos de voz"
    CategoriaPlan.SMS -> "Mensajes SMS"
    CategoriaPlan.EXTRA -> "Datos Extra (no con saldo)"
    CategoriaPlan.HOGAR -> "Nauta Hogar"
    CategoriaPlan.NAUTA_PLUS -> "Nauta Plus"
}

fun GrupoServicio.titulo(): String = when (this) {
    GrupoServicio.PLAN_AMIGO -> "Plan Amigo"
    GrupoServicio.TARIFA_CONSUMO -> "Tarifa por consumo"
}

private fun GrupoServicio.explicacion(): String? = when (this) {
    GrupoServicio.PLAN_AMIGO -> "Llamadas y SMS más baratos a tus números amigos."
    GrupoServicio.TARIFA_CONSUMO -> "Decide si internet puede gastar tu saldo principal cuando se acaban los datos."
}

@Composable
private fun TituloSeccion(titulo: String, detalle: String? = null) {
    Column(Modifier.padding(top = ConnectTheme.espaciado.m, bottom = 2.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        if (detalle != null) Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Borde y fondo de una tarjeta elegible: resaltada con el acento cuando está elegida. */
@Composable
private fun TarjetaElegible(elegida: Boolean, alElegir: () -> Unit, modifier: Modifier, contenido: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val toque = remember { MutableInteractionSource() }
    Surface(shape = RoundedCornerShape(24.dp), color = if (elegida) c.primaryContainer.copy(alpha = 0.45f) else c.surfaceContainer,
        border = if (elegida) BorderStroke(2.dp, c.primary) else null,
        modifier = modifier.fillMaxWidth().rebote(toque)
            .selectable(elegida, interactionSource = toque, indication = ripple(), role = Role.RadioButton, onClick = alElegir)) {
        contenido()
    }
}

@Composable
private fun TarjetaPlan(plan: Plan, elegida: Boolean, alElegir: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    TarjetaElegible(elegida, alElegir, modifier) {
        Column(Modifier.padding(e.l), verticalArrangement = Arrangement.spacedBy(e.s)) {
            Row(verticalAlignment = Alignment.Top) {
                if (Canal.USSD_133 in plan.canales) BotonFavorito(Favoritos.dePlan(plan.id), plan.nombre)
                Text(plan.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(top = 12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(precioTexto(plan.precio), style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = CIFRAS),
                        fontWeight = FontWeight.Bold)
                    Text(plan.moneda.name, style = MaterialTheme.typography.labelMedium, color = c.secondary, fontWeight = FontWeight.Bold)
                }
            }
            // Envuelve en varias líneas: con letra grande no se esconde nada a la derecha.
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.contenido.resumen().forEach { Etiqueta(it, c.primaryContainer, c.onPrimaryContainer) }
                Etiqueta(plan.vigenciaDias?.let { if (it == 1) "1 día" else "$it días" } ?: "Vigencia: consulta ETECSA",
                    c.surfaceContainerHighest, c.onSurfaceVariant)
            }
            if (!plan.verificado) PorConfirmar()
            plan.contenido.nota?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            if (Canal.USSD_133 !in plan.canales) Text("Se compra en: ${plan.canales.joinToString(", ") { it.texto() }}",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun TarjetaServicio(s: Servicio, elegida: Boolean, alElegir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    TarjetaElegible(elegida, alElegir, Modifier) {
        Column(Modifier.padding(e.l), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.nombre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                s.precio?.let {
                    Text("${precioTexto(it)} ${s.moneda.name}", style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS),
                        fontWeight = FontWeight.Bold)
                }
            }
            s.descripcion?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
            if (!s.verificado && s.precio != null) PorConfirmar()
        }
    }
}

@Composable
private fun PorConfirmar() {
    Etiqueta("Por confirmar con ETECSA", ConnectTheme.estado.avisoFondo, ConnectTheme.estado.aviso, Iconos.Info)
}

/** Paso a paso de «Contratar». Ningún camino compra sin que la persona confirme en el menú de ETECSA. */
@Composable
private fun DialogoContratar(cosa: Contratable, ranura: Int, paso: PasoCompra, info: List<String>, alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val precio = cosa.precio?.let { "${precioTexto(it)} CUP" + if (cosa.precioPorConfirmar) " (por confirmar)" else "" }
    fun marcar(codigo: String) {
        // ACTION_DIAL: abre el marcador con el código escrito; la persona pulsa llamar (y elige la SIM si se lo pide).
        contexto.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(codigo))))
        alCerrar()
    }
    when (paso) {
        is PasoCompra.Menu133 -> AlertDialog(onDismissRequest = alCerrar,
            title = { Text("Revisa la compra") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(cosa.nombre, style = MaterialTheme.typography.titleMedium)
                precio?.let { Text("Precio: $it", fontWeight = FontWeight.SemiBold) }
                Text("Se cobra del saldo de la SIM $ranura.")
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Cómo comprarlo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("Se abrirá el marcador con ${paso.codigoMenu}. Pulsa llamar y sigue estos pasos:")
                        Text(paso.pasos ?: "Busca «${paso.buscar}» en el menú.", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        if (paso.ruta != null) Text(if (paso.rutaDeducida) "Si el menú no coincide, busca «${paso.buscar}»."
                            else "En el menú verás «${paso.buscar}».", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("La compra no se puede deshacer. ETECSA te pedirá confirmar antes de cobrar.", color = ConnectTheme.estado.aviso,
                    style = MaterialTheme.typography.bodySmall)
                if (info.isNotEmpty()) {
                    Text("Bueno saber", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    info.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
            } },
            confirmButton = { Button(onClick = {
                paso.pasos?.let { android.widget.Toast.makeText(contexto, "*133#: $it", android.widget.Toast.LENGTH_LONG).show() }
                marcar(paso.codigoMenu)
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir ${paso.codigoMenu}") } },
            dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } })
        is PasoCompra.Resumen -> {
            val t = LocalTelefonia.current
            var enviado by remember { mutableStateOf(false) }
            AlertDialog(onDismissRequest = alCerrar,
                icon = { Mascota(if (enviado) EstadoMascota.EXITO else EstadoMascota.CARGANDO, tamano = 56.dp) },
                title = { Text(if (enviado) "Confirma en la ventana de ETECSA" else "¿Comprar ${cosa.nombre}?") },
                text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!enviado) {
                        Text(cosa.nombre, style = MaterialTheme.typography.titleMedium)
                        precio?.let { Text("Precio: $it", fontWeight = FontWeight.SemiBold) }
                        Text("Se cobra del saldo de la SIM $ranura.")
                        Text("Al tocar «Comprar», ETECSA te preguntará «¿Desea comprar…? Marque 1 para confirmar». Escribe 1 y pulsa Enviar.")
                        if (!paso.comprobado) Surface(color = ConnectTheme.estado.avisoFondo, shape = RoundedCornerShape(12.dp)) {
                            Text("Este código sigue el mismo camino que los ya probados. La primera vez, comprueba que ETECSA te pide confirmar; si no aparece esa pregunta, cancela.",
                                color = ConnectTheme.estado.aviso, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                        Text("La compra no se puede deshacer.", color = ConnectTheme.estado.aviso, style = MaterialTheme.typography.bodySmall)
                        if (info.isNotEmpty()) {
                            Text("Bueno saber", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            info.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                    } else {
                        Text("Escribe 1 y pulsa Enviar en la ventana de ETECSA. Si cancelas allí, no se cobra nada.")
                        Text("En unos segundos ARVIKO consulta tu saldo para que veas cómo quedó.", style = MaterialTheme.typography.bodySmall)
                        paso.guia?.pasos?.let { Text("Si no se abrió la pregunta: marca *133# y $it.".replace("y Pulsa", "pulsa"),
                            style = MaterialTheme.typography.bodySmall) }
                    }
                } },
                confirmButton = {
                    if (!enviado) Button(onClick = {
                        val ok = t?.comprar(cosa.id, cosa.nombre, ((cosa.precio ?: 0.0) * 100).toLong(), paso.codigo)
                            ?: run { marcar(paso.codigo); false }
                        if (ok) enviado = true
                        else android.widget.Toast.makeText(contexto, "Espera un momento antes de otra compra.", android.widget.Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Comprar") }
                    else Button(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Listo") }
                },
                dismissButton = { if (!enviado) TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar") } })
        }
        is PasoCompra.CanalExterno -> AlertDialog(onDismissRequest = alCerrar,
            title = { Text(cosa.nombre) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Este plan no se compra con saldo: se compra en ${paso.canal.texto()}.")
                info.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { TextButton(onClick = alCerrar) { Text("Entendido") } })
    }
}
