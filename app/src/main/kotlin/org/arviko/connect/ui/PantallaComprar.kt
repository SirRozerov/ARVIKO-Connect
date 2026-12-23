package org.arviko.connect.ui

import org.arviko.connect.core.designsystem.esNegroPuro
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import org.arviko.connect.core.designsystem.Marca
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.platform.testTag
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
    val t = LocalTelefonia.current
    val ranura = org.arviko.connect.datos.SimsPersonales.conCual(androidx.compose.ui.platform.LocalContext.current, t?.sim)
    var abierto by remember { mutableStateOf<Contratable?>(null) }
    // Solo lo que se compra con saldo por *133# con su código: lo demás (horas Nauta, Hogar, Datos Extra) va en una nota.
    val planes = remember(filtro) { catalogo.planes.filter { it.categoria in filtro.categorias && seCompraAqui(it) } }
    val e = ConnectTheme.espaciado
    val c = MaterialTheme.colorScheme
    var elegido by rememberSaveable { mutableStateOf<String?>(null) }
    // Si el filtro esconde el paquete elegido, la barra de comprar se va: nunca se compra algo que no está a la vista.
    val plan = planes.firstOrNull { it.id == elegido }
    val compras = t?.compras()?.value.orEmpty()
    val saldoCentimos = saldoCupDe(t?.ultimas()?.value?.firstOrNull { it.tipo == org.arviko.connect.core.model.TipoConsulta.SALDO.name }?.respuesta)
    val habitual = remember(compras) { planHabitual(compras, catalogo.planes, System.currentTimeMillis()) }
    val abajo = relleno.calculateBottomPadding()

    Column(modifier) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(
            start = relleno.calculateStartPadding(LayoutDirection.Ltr), end = relleno.calculateEndPadding(LayoutDirection.Ltr),
            top = relleno.calculateTopPadding(), bottom = if (plan == null) abajo else 8.dp),
            verticalArrangement = Arrangement.spacedBy(e.s)) {
            item { Column(verticalArrangement = Arrangement.spacedBy(e.s)) {
                if (t != null && (t.sims.size > 1 || (t.hayVariasRanuras && !t.puedeListarSims))) ElegirSim(t)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(e.s)) {
                    FiltroPlan.entries.forEach { f ->
                        FilterChip(selected = f == filtro, onClick = { filtro = f }, label = { Text(f.titulo) },
                            shape = RoundedCornerShape(50), border = null,
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(selectedContainerColor = AZUL_BOTON,
                                selectedLabelColor = androidx.compose.ui.graphics.Color.White, containerColor = c.surfaceContainer),
                            modifier = Modifier.heightIn(min = 48.dp).pulsable())
                    }
                }
            } }
            if (habitual != null && filtro == FiltroPlan.TODOS) item(key = "habitual") {
                val (siempre, veces) = habitual
                ListaPlana {
                    FilaPlana("Tu plan de siempre: ${siempre.nombre}", detalle = "Lo compraste $veces veces en 3 meses · ${precioTexto(siempre.precio)} CUP",
                        icono = Iconos.Estrella) { BotonPlano("Comprar", Modifier.width(92.dp), principal = true) { abierto = siempre.contratable() } }
                }
            }
            if (saldoCentimos != null && filtro == FiltroPlan.TODOS) item(key = "alcance") {
                val alcance = remember(saldoCentimos) { queMeAlcanza(saldoCentimos, catalogo.planes) }
                var verAlcance by rememberSaveable { mutableStateOf(false) }
                if (verAlcance) TarjetaAlcance(alcance, { p -> abierto = p.contratable() }, cerrar = { verAlcance = false })
                else LineaAlcance(alcance, { verAlcance = true })
            }
            if (planes.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(e.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                    Mascota(EstadoMascota.VACIO, tamano = 80.dp)
                    Text("No hay planes de este tipo.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            planes.groupBy { it.categoria }.entries.forEachIndexed { i, (categoria, lista) ->
                item(key = "g-$categoria") {
                    GrupoPlanes(categoria.titulo(), lista, plan?.id, { elegido = it }, Modifier.aparecer(i))
                }
            }
            item(key = "nota-fuera") {
                Text("ETECSA siempre te pide marcar 1 antes de cobrar. Las horas Nauta y Nauta Hogar se compran en Transfermóvil. Los Datos Extra no se compran con saldo. Precios revisados el ${fechaCorta(catalogo.revisado)}.",
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = e.s))
            }
        }
        var ultimo by remember { mutableStateOf(plan) }
        if (plan != null) ultimo = plan
        val quieta = sinAnimaciones()
        AnimatedVisibility(plan != null,
            enter = if (quieta) EnterTransition.None else androidx.compose.animation.expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = if (quieta) ExitTransition.None else androidx.compose.animation.shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()) {
            ultimo?.let { p -> BarraComprar(p, (abajo - e.l).coerceAtLeast(0.dp)) { abierto = p.contratable() } }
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
    DialogoDe(cosa, org.arviko.connect.datos.SimsPersonales.conCual(androidx.compose.ui.platform.LocalContext.current, LocalTelefonia.current?.sim), alCerrar)
}

@Composable
private fun DialogoDe(cosa: Contratable, ranura: String, alCerrar: () -> Unit) {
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
        modifier = Modifier.semantics { contentDescription = if (fijado) "Quitar $nombre de favoritos" else "Añadir $nombre a favoritos" }.pulsable()) {
        androidx.compose.material3.Icon(Iconos.Estrella, contentDescription = null,
            tint = if (fijado) ConnectTheme.estado.aviso else MaterialTheme.colorScheme.onSurfaceVariant)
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

/**
 * «¿Qué plan me conviene?»: el plan que más ha comprado la persona en los últimos 90 días (al menos 2
 * veces). Sin historial, nada: no se inventa una recomendación.
 */
fun planHabitual(compras: List<org.arviko.connect.datos.CompraApuntada>, planes: List<Plan>, ahora: Long): Pair<Plan, Int>? {
    val desde = ahora - 90L * 24 * 3600 * 1000
    val porId = planes.filter(::seCompraAqui).associateBy { it.id }
    return compras.filter { it.fechaMs >= desde && it.productoId in porId }
        .groupingBy { it.productoId }.eachCount()
        .filter { it.value >= 2 }.maxByOrNull { it.value }
        ?.let { (id, n) -> porId.getValue(id) to n }
}

/** Lo que se puede comprar desde ARVIKO: con saldo, por *133#, y con su código en el catálogo. */
fun seCompraAqui(p: Plan): Boolean = Canal.USSD_133 in p.canales && p.codigoDirecto != null

@Composable
private fun GrupoPlanes(titulo: String, planes: List<Plan>, elegido: String?, elegir: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        TituloLista(titulo)
        ListaPlana(Modifier.selectableGroup()) {
            planes.forEach { p -> FilaPlan(p, p.id == elegido) { elegir(p.id) } }
        }
        // Nota común del grupo (p. ej. el bono .cu), una vez y no en cada opción.
        planes.mapNotNull { it.contenido.nota }.distinct().singleOrNull()?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
    }
}

@Composable
private fun FilaPlan(p: Plan, elegida: Boolean, elegir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val detalle = (p.contenido.resumen() + listOfNotNull(p.vigenciaDias?.let { if (it == 1) "1 día" else "$it días" })).joinToString(" · ")
    FilaPlana(p.nombre, Modifier.selectable(elegida, role = Role.RadioButton, onClick = elegir), detalle.takeIf { it.isNotEmpty() && it != p.nombre }, elegida = elegida) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(precioTexto(p.precio), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = CIFRAS), fontWeight = FontWeight.Bold)
            Text(" CUP", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}

/** Va en su propio hueco, encima de las pestañas: no tapa ningún plan. */
@Composable
private fun BarraComprar(p: Plan, abajo: androidx.compose.ui.unit.Dp, comprar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.surfaceContainerHigh, contentColor = c.onSurface, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp), modifier = Modifier.fillMaxWidth().testTag("barra-comprar")) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp + abajo), verticalAlignment = Alignment.CenterVertically) {
            BotonFavorito(Favoritos.dePlan(p.id), p.nombre)
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(p.nombre, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("${precioTexto(p.precio)} CUP · ETECSA te pedirá marcar 1", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            BotonPlano("Comprar", Modifier.width(108.dp).semantics { contentDescription = "Comprar ${p.nombre} por ${precioTexto(p.precio)} CUP" },
                principal = true, alTocar = comprar)
        }
    }
}

/** Paso a paso de «Contratar». Ningún camino compra sin que la persona confirme en el menú de ETECSA. */
@Composable
private fun DialogoContratar(cosa: Contratable, ranura: String, paso: PasoCompra, info: List<String>, alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    // Un precio sin confirmar no se enseña (Roz, 9 dic 2026: nada sin confirmar en la app).
    val precio = cosa.precio?.takeIf { !cosa.precioPorConfirmar }?.let { "${precioTexto(it)} CUP" }
    fun marcar(codigo: String) {
        // Si hay otra operación con la ventana de ETECSA abierta, no se abre una nueva.
        if (org.arviko.connect.telefonia.VentanaEtecsa.abierta(contexto)) {
            android.widget.Toast.makeText(contexto, org.arviko.connect.telefonia.VentanaEtecsa.TEXTO, android.widget.Toast.LENGTH_LONG).show()
            alCerrar(); return
        }
        // ACTION_DIAL: abre el marcador con el código escrito; la persona pulsa llamar (y elige la SIM si se lo pide).
        // Desde aquí puede confirmar una compra en ETECSA: cuenta como operación de dinero.
        org.arviko.connect.telefonia.VentanaEtecsa.abrir(contexto)
        org.arviko.connect.telefonia.abrirMarcador(contexto, codigo)
        alCerrar()
    }
    when (paso) {
        is PasoCompra.Menu133 -> AlertDialog(onDismissRequest = alCerrar,
            title = { Text("Revisa la compra") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(cosa.nombre, style = MaterialTheme.typography.titleMedium)
                precio?.let { Text("Precio: $it", fontWeight = FontWeight.SemiBold) }
                Text("Se cobra del saldo de $ranura.")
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
            confirmButton = { BotonPrincipal(onClick = {
                paso.pasos?.let { android.widget.Toast.makeText(contexto, "*133#: $it", android.widget.Toast.LENGTH_LONG).show() }
                marcar(paso.codigoMenu)
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir ${paso.codigoMenu}") } },
            dismissButton = { TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
        is PasoCompra.Resumen -> {
            val t = LocalTelefonia.current
            var enviado by remember { mutableStateOf(false) }
            AlertDialog(onDismissRequest = alCerrar,
                icon = { androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Mascota(if (enviado) EstadoMascota.CELEBRA else EstadoMascota.ALEGRE, tamano = 56.dp)
                    ConfetiPixel(if (enviado) 1 else 0, Modifier.matchParentSize())
                } },
                title = { Text(if (enviado) "Confirma en la ventana de ETECSA"
                    else "¿Comprar ${cosa.nombre}" + (cosa.precio?.let { " por ${precioTexto(it)} CUP" } ?: "") + " con $ranura?") },
                text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!enviado) {
                        precio?.let { Text(it, style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = CIFRAS),
                            fontWeight = FontWeight.ExtraBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().testTag("resumen-grande")) }
                        Text(cosa.nombre, style = MaterialTheme.typography.titleMedium)
                        Text("Se cobra del saldo de $ranura.")
                        Text("Al deslizar, ETECSA te preguntará «¿Desea comprar…? Marque 1 para confirmar». Escribe 1 y pulsa Enviar.")
                        if (!paso.comprobado) Surface(color = ConnectTheme.estado.avisoFondo, shape = RoundedCornerShape(12.dp)) {
                            Text("Este código sigue el mismo camino que los ya probados. La primera vez, comprueba que ETECSA te pide confirmar; si no aparece esa pregunta, cancela.",
                                color = ConnectTheme.estado.aviso, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                        Text("La compra no se puede deshacer.", color = ConnectTheme.estado.aviso, style = MaterialTheme.typography.bodySmall)
                        if (info.isNotEmpty()) {
                            Text("Bueno saber", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            info.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        ConfirmarDeslizando("Desliza para comprar", {
                            val centimos = ((cosa.precio ?: 0.0) * 100).toLong()
                            conVerificacion(contexto, centimos, "Confirma la compra de ${cosa.nombre}") {
                                if (t == null) { marcar(paso.codigo); return@conVerificacion }
                                val motivo = t.comprar(cosa.id, cosa.nombre, centimos, paso.codigo)
                                if (motivo == null) enviado = true
                                else { android.widget.Toast.makeText(contexto, motivo, android.widget.Toast.LENGTH_LONG).show(); alCerrar() }
                            }
                        }, Modifier.padding(top = 8.dp))
                    } else {
                        Text("Escribe 1 y pulsa Enviar en la ventana de ETECSA. Si cancelas allí, no se cobra nada.")
                        Text("Si ETECSA dice «Opción no válida», no se compró nada: cancela y avísanos.", style = MaterialTheme.typography.bodySmall)
                        Text("Luego toca «Saldo» en Inicio para ver cómo quedó.", style = MaterialTheme.typography.bodySmall)
                    }
                } },
                confirmButton = {
                    if (enviado) BotonPrincipal(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Listo") }
                },
                dismissButton = { if (!enviado) TextButton(onClick = alCerrar, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
        }
        is PasoCompra.CanalExterno -> AlertDialog(onDismissRequest = alCerrar,
            title = { Text(cosa.nombre) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Este plan no se compra con saldo: se compra en ${paso.canal.texto()}.")
                info.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { TextButton(onClick = alCerrar, modifier = Modifier.pulsable()) { Text("Entendido") } })
    }
}
