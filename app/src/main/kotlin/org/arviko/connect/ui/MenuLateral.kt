package org.arviko.connect.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.BuildConfig
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.model.TipoConsulta

enum class SeccionMenu(val titulo: String, val icono: ImageVector) {
    INFO("Información útil", Iconos.Info),
    REGISTRO("Registro", Iconos.Reloj),
    SERVICIOS("Servicios", Iconos.Web),
    RED("Red", Iconos.Senal),
    ESTADO("Estado de la app", Iconos.Info),
    AYUDA("Ayuda", Iconos.Pregunta),
}

@Composable
fun ContenidoMenu(pestana: Pestana, seccion: SeccionMenu?, alElegirPestana: (Pestana) -> Unit, alElegirSeccion: (SeccionMenu) -> Unit, abierto: Boolean = true) {
    val c = LocalContext.current
    val urls = remember { CargadorCatalogo.incluido().urlsOficiales.associateBy { it.id } }
    val vidrio = cristalActivo()
    val formaMenu = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
    ModalDrawerSheet(modifier = Modifier.cristal(formaMenu, conFondo = true, casiSolido = true), drawerShape = formaMenu,
        drawerContainerColor = if (vidrio) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        drawerContentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArvikoTocable(EstadoMascota.ALEGRE, tamano = 44.dp)
                Column(Modifier.padding(start = 10.dp)) {
                    Text("ARVIKO Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() })
                    Text("Versión ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            listOf(Pestana.INICIO, Pestana.COMPRAR, Pestana.NAUTA).forEachIndexed { i, p ->
                FilaMenu(p.titulo, p.icono, seccion == null && pestana == p, Modifier.aparecerCuando(abierto, i)) { alElegirPestana(p) }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            SeccionMenu.entries.forEachIndexed { i, s ->
                FilaMenu(s.titulo, s.icono, seccion == s, Modifier.aparecerCuando(abierto, i + 3)) { alElegirSeccion(s) }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp).aparecerCuando(abierto, 9), color = MaterialTheme.colorScheme.outlineVariant)
            Text("Se abren en tu navegador", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, bottom = 2.dp).aparecerCuando(abierto, 9))
            val externas = listOfNotNull(urls["etecsa"]?.let { "Portal ETECSA" to it.url }, urls["portal_nauta"]?.let { "Portal Nauta" to it.url }) +
                ("Código en GitHub" to org.arviko.connect.acerca.Enlaces.GITHUB)
            externas.forEachIndexed { i, (nombre, url) ->
                FilaMenu(nombre, if (nombre.startsWith("Código")) Iconos.Github else Iconos.Web, false, Modifier.aparecerCuando(abierto, 9 + i)) {
                    if (nombre.startsWith("Código")) abrirWeb(c, url) else abrirOficial(c, url)
                }
            }
        }
    }
}

@Composable
private fun FilaMenu(titulo: String, icono: ImageVector, elegida: Boolean, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(FORMA_BOTON).background(if (elegida) AZUL_BOTON else androidx.compose.ui.graphics.Color.Transparent)
        .selectable(elegida, role = androidx.compose.ui.semantics.Role.Tab, onClick = alTocar).heightIn(min = 46.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icono, null, tint = if (elegida) androidx.compose.ui.graphics.Color.White else c.primary, modifier = Modifier.size(21.dp))
        Text(titulo, style = MaterialTheme.typography.titleSmall, color = if (elegida) androidx.compose.ui.graphics.Color.White else c.onSurface,
            modifier = Modifier.padding(start = 14.dp))
    }
}

/**
 * Franja del borde izquierdo que abre el menú al deslizar. Solo 200 dp de alto: Android no deja quitarle
 * más borde a su gesto «atrás», y fuera de la franja ese gesto sigue funcionando como siempre.
 */
@Composable
fun BordeMenu(abrir: () -> Unit, modifier: Modifier = Modifier) {
    val umbral = with(LocalDensity.current) { 24.dp.toPx() }
    val recorrido = remember { floatArrayOf(0f) }
    Box(modifier.width(20.dp).height(200.dp).systemGestureExclusion()
        .draggable(rememberDraggableState { d -> recorrido[0] += d; if (recorrido[0] > umbral) { recorrido[0] = 0f; abrir() } },
            Orientation.Horizontal, onDragStarted = { recorrido[0] = 0f })
        .semantics { contentDescription = "Desliza para abrir el menú" })
}

@Composable
fun PaginaSeccion(seccion: SeccionMenu, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.m)) {
        when (seccion) {
            SeccionMenu.INFO -> { ConsultasRapidas(); Tarifas(); InformacionUtil(titulo = "Datos útiles") }
            SeccionMenu.REGISTRO -> Historial()
            SeccionMenu.SERVICIOS -> { NumerosServicio(); EnlacesOficiales() }
            SeccionMenu.RED -> PantallaRed()
            SeccionMenu.ESTADO -> PantallaEstado()
            SeccionMenu.AYUDA -> {
                GuiaInstalacion()
                Bloque("Mensajes de ETECSA", Iconos.Info) {
                    Text("Lo que significa cada aviso que ETECSA ha mandado en nuestras pruebas, y qué hacer.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AyudaSinInternet(GUIA_ERRORES)
                }
                Bloque("Preguntas frecuentes", Iconos.Pregunta) { AyudaSinInternet() }
            }
        }
    }
}

private val CONSULTAS = listOf(
    TipoConsulta.SALDO to "Saldo y datos", TipoConsulta.BONO to "Bono", TipoConsulta.DATOS to "Datos",
    TipoConsulta.VOZ to "Minutos", TipoConsulta.SMS to "SMS", TipoConsulta.PROXIMA_RECARGA to "Cuándo puedo recargar",
)

// Sin códigos a la vista: cada fila consulta por la misma vía que Inicio.
@Composable
private fun ConsultasRapidas() {
    val t = LocalTelefonia.current
    val codigos = remember { CargadorCatalogo.incluido().codigos.associateBy { it.id } }
    Bloque("Consultar", Iconos.Saldo) {
        CONSULTAS.forEach { (tipo, nombre) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(nombre, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                androidx.compose.material3.TextButton(enabled = t != null, modifier = Modifier.heightIn(min = 48.dp).pulsable(t != null),
                    onClick = { codigos[idDe(tipo)]?.let { t?.consultar(tipo, it.codigo) } }) { Text("Consultar") }
            }
        }
    }
}

@Composable
private fun Tarifas() {
    val col = MaterialTheme.colorScheme
    val grupos = remember { CargadorCatalogo.incluido().planes.filter { it.verificado }.groupBy { it.categoria } }
    Bloque("Tarifas comprobadas", Iconos.Comprar) {
        Text("Solo precios confirmados por ETECSA.", style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant)
        grupos.forEach { (categoria, planes) ->
            Text(categoria.titulo(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            planes.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.nombre, style = MaterialTheme.typography.bodyMedium)
                        p.vigenciaDias?.let { Text("$it días", style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant) }
                    }
                    Text("${cantidadTexto(p.precio)} ${p.moneda.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
