package org.arviko.connect.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.catalog.CargadorCatalogo
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.telefonia.abrirMarcador

/**
 * Abre una web oficial en una pestaña del navegador (Custom Tab si el navegador lo admite;
 * sin librerías: es el extra estándar del protocolo). Solo direcciones del catálogo.
 */
fun abrirOficial(c: Context, url: String) {
    val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
    org.arviko.connect.telefonia.abrirSeguro(c, i, "Instala un navegador para abrir esta página.")
}

/** Enlaces oficiales: Portal Nauta, web de ETECSA y planes. */
@Composable
fun EnlacesOficiales(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val urls = remember { CargadorCatalogo.incluido().urlsOficiales.filter { it.id != "portal_wifi" } }
    Bloque("Webs oficiales", Iconos.Wifi, modifier) {
        Text("Se abren en tu navegador. ARVIKO no ve lo que hagas en ellas.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        urls.forEach { u ->
            OutlinedButton(onClick = { abrirOficial(c, u.url) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)) {
                Text(u.nombre)
            }
        }
    }
}

/** Información útil en lenguaje sencillo; cada dato con su fuente o «por confirmar». */
@Composable
fun InformacionUtil(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val info = remember { CargadorCatalogo.incluido().infoUtil }
    val col = MaterialTheme.colorScheme
    Bloque("Información útil", Iconos.Info, modifier) {
        info.forEachIndexed { i, d ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = col.outlineVariant)
            Column(Modifier.fillMaxWidth()) {
                Text(d.titulo, style = MaterialTheme.typography.titleSmall)
                Text(d.texto, style = MaterialTheme.typography.bodyMedium, color = col.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (d.porConfirmar) Etiqueta("Por confirmar", ConnectTheme.estado.avisoFondo, ConnectTheme.estado.aviso)
                    else d.fuenteFecha?.let { Text("Revisado el ${fechaCorta(it)}", style = MaterialTheme.typography.labelSmall, color = col.onSurfaceVariant) }
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    d.numero?.let { n ->
                        TextButton(onClick = { abrirMarcador(c, n) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Llamar al $n") }
                    }
                    d.fuenteUrl?.takeIf { d.numero == null }?.let { u ->
                        TextButton(onClick = { abrirOficial(c, u) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ver fuente") }
                    }
                }
            }
        }
    }
}
