package org.arviko.connect.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.parser.ParserSms
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SmsLeido(val fechaMs: Long, val sms: ParserSms.SmsEtecsa)

/**
 * Lee del buzón SOLO los mensajes cuyo remitente es de ETECSA (últimos 90 días, máximo 20).
 * No toca mensajes de personas. No guarda nada: se lee al abrir y se olvida al cerrar.
 */
fun leerSmsEtecsa(c: Context, ahora: Long = System.currentTimeMillis()): List<SmsLeido> {
    if (!concedido(c, Manifest.permission.READ_SMS)) return emptyList()
    val desde = ahora - 90L * 24 * 3600 * 1000
    val salida = mutableListOf<SmsLeido>()
    runCatching {
        c.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?", arrayOf(desde.toString()), "${Telephony.Sms.DATE} DESC")?.use { cur ->
            while (cur.moveToNext() && salida.size < 40) {
                if (!ParserSms.esDeEtecsa(cur.getString(0))) continue
                val sms = ParserSms.leer(cur.getString(1).orEmpty().take(500))
                if (sms.mostrar) salida += SmsLeido(cur.getLong(2), sms)
            }
        }
    }
    return ParserSms.sinRepetidos(salida) { it.sms.texto }.take(20)
}

@Composable
fun MensajesEtecsa(modifier: Modifier = Modifier) {
    val c = LocalContext.current
    var permiso by remember { mutableStateOf(concedido(c, Manifest.permission.READ_SMS)) }
    var negado by remember { mutableStateOf(false) }
    var lista by remember { mutableStateOf<List<SmsLeido>?>(null) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { si ->
        permiso = si; negado = !si
    }
    // Si se concede desde los ajustes de Android, al volver ya cuenta.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { permiso = concedido(c, Manifest.permission.READ_SMS); onPauseOrDispose { } }
    LaunchedEffect(permiso) { if (permiso) lista = withContext(Dispatchers.IO) { leerSmsEtecsa(c) } }
    val col = MaterialTheme.colorScheme
    val formato = remember { SimpleDateFormat("dd-MM HH:mm", Locale.forLanguageTag("es")) }

    Bloque("Mensajes de ETECSA", Iconos.Info, modifier) {
        if (!permiso) {
            Text("Opcional: ARVIKO puede leer solo los SMS que te manda ETECSA (recargas, planes, avisos) para resumírtelos. Nunca lee mensajes de personas ni guarda nada.",
                style = MaterialTheme.typography.bodyMedium, color = col.onSurfaceVariant)
            OutlinedButton(onClick = { pedir.launch(Manifest.permission.READ_SMS) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp)) { Text("Leer mis SMS de ETECSA") }
            if (negado) {
                Text("Si Android no te deja darlo («ajuste restringido»): abre Información de la app, toca los tres puntos ⋮ arriba a la derecha, «Permitir ajustes restringidos», y vuelve a intentarlo.",
                    style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                TextButton(onClick = {
                    runCatching { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null))
                        .apply { if (c !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir información de la app") }
            }
            return@Bloque
        }
        val l = lista
        when {
            l == null -> Text("Leyendo…", style = MaterialTheme.typography.bodyMedium)
            l.isEmpty() -> Text("No hay mensajes de ETECSA en los últimos 90 días.", style = MaterialTheme.typography.bodyMedium)
            else -> l.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = col.outlineVariant)
                Column {
                    Text(listOfNotNull(s.sms.tipo.titulo, s.sms.plan, s.sms.importeCentimos?.let { "${cup(it)} CUP" },
                        s.sms.saldoCentimos?.let { "saldo ${cup(it)} CUP" }, s.sms.fecha?.let { "${it.dayOfMonth}-${it.monthValue}-${it.year}" })
                        .joinToString(" · ") + " — " + formato.format(Date(s.fechaMs)), style = MaterialTheme.typography.titleSmall)
                    Text(s.sms.texto, style = MaterialTheme.typography.bodySmall, color = col.onSurfaceVariant, maxLines = 3)
                }
            }
        }
        Text("Las promociones de ETECSA no se muestran. Si algo sale mal clasificado, el texto original está debajo.",
            style = MaterialTheme.typography.labelSmall, color = col.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}
