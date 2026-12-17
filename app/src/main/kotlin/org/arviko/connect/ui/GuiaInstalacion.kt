package org.arviko.connect.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.Iconos
import java.security.MessageDigest

const val HUELLA_OFICIAL = "75:36:28:EA:89:56:DA:65:69:61:CE:42:7A:68:FA:DD:5D:31:91:34:0B:7C:53:4F:37:52:6B:A4:E6:C2:FF:A5"

/** Lo que enseña cada dibujo: un aviso de Android genérico con el botón que hay que tocar marcado. */
internal data class PasoInstalacion(val titulo: String, val texto: String, val aviso: String?, val botones: List<String>, val marcado: Int)

internal val PASOS_INSTALACION = listOf(
    PasoInstalacion("1. Descarga desde ARVIKO",
        "Baja el APK solo de la web de ARVIKO o de su canal. Si te lo pasan por otra vía, comprueba la firma (paso 5).",
        null, emptyList(), -1),
    PasoInstalacion("2. Permite instalar",
        "Al abrir el archivo, Android puede pedir permiso para instalar desde tu navegador o tu gestor de archivos. Actívalo solo para esa app.",
        "Por seguridad, tu teléfono no permite instalar apps de esta fuente.", listOf("Cancelar", "Ajustes"), 1),
    PasoInstalacion("3. Si sale el aviso de Play Protect",
        "Google avisa de las apps que no vienen de Play Store. Toca «Más detalles» y después «Instalar de todas formas».",
        "App no verificada. Play Protect no conoce esta app.", listOf("Más detalles", "Instalar de todas formas"), 1),
    PasoInstalacion("4. Para actualizar, instala encima",
        "No desinstales la versión que tienes: si desinstalas, se borran tus cuentas Nauta y tu historial. Instalar encima lo conserva todo.",
        "¿Quieres actualizar esta app?", listOf("Cancelar", "Actualizar"), 1),
    PasoInstalacion("5. Si un antivirus la marca",
        "Algunos antivirus marcan cualquier app que no viene de Play Store, aunque no haga nada malo. ARVIKO no lee tus SMS ni tus contactos y su código es público en GitHub. Si dudas, comprueba la firma abajo.",
        null, emptyList(), -1),
)

@Composable
fun GuiaInstalacion() {
    var abierta by rememberSaveable { mutableStateOf(false) }
    Bloque("Cómo instalar o actualizar", Iconos.Info) {
        Text("Avisos de Android y de Play Protect al instalar, cómo actualizar sin perder nada y cómo comprobar que la app es la oficial.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.material3.FilledTonalButton(onClick = { abierta = !abierta },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).pulsable()) {
            Text(if (abierta) "Ocultar los pasos" else "Ver los pasos")
        }
        if (abierta) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PASOS_INSTALACION.forEach { p ->
                Column {
                    Text(p.titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(p.texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp))
                    p.aviso?.let { DibujoAviso(it, p.botones, p.marcado, Modifier.padding(top = 8.dp)) }
                }
            }
            FirmaInstalada()
        }
    }
}

@Composable
private fun DibujoAviso(aviso: String, botones: List<String>, marcado: Int, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(220.dp).border(3.dp, c.outline, RoundedCornerShape(22.dp))
            .background(c.surfaceContainerHighest, RoundedCornerShape(22.dp)).padding(10.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).background(c.outline, CircleShape))
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().background(c.surface, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Text(aviso, style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                Box(Modifier.padding(top = 8.dp).fillMaxWidth(0.7f).height(6.dp).background(c.outlineVariant, CircleShape))
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                    botones.forEachIndexed { i, b ->
                        val elegido = i == marcado
                        Text(b, style = MaterialTheme.typography.labelSmall, fontWeight = if (elegido) FontWeight.Bold else FontWeight.Normal,
                            color = if (elegido) c.secondary else c.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp)
                                .then(if (elegido) Modifier.border(2.dp, c.secondary, RoundedCornerShape(8.dp)) else Modifier)
                                .padding(horizontal = 6.dp, vertical = 4.dp))
                    }
                }
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(28.dp).background(c.surfaceContainer, RoundedCornerShape(8.dp)))
        }
    }
}

@Composable
private fun FirmaInstalada() {
    val contexto = LocalContext.current
    val huella = remember { huellaFirma(contexto) }
    val c = MaterialTheme.colorScheme
    Column {
        Text("Comprobar la firma", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(when {
            huella == null -> "No se pudo leer la firma de esta copia."
            huella == HUELLA_OFICIAL -> "Esta copia está firmada con la llave oficial de ARVIKO Connect."
            else -> "Esta copia NO tiene la firma oficial. Desinstálala solo si la bajaste de otro sitio y vuelve a bajarla de la web de ARVIKO."
        }, style = MaterialTheme.typography.bodyMedium, color = if (huella == HUELLA_OFICIAL) c.secondary else c.error,
            modifier = Modifier.padding(top = 4.dp))
        Text("Huella oficial (SHA-256):\n$HUELLA_OFICIAL", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))
    }
}

internal fun huellaFirma(c: Context): String? = runCatching {
    val pm = c.packageManager
    val bytes = if (Build.VERSION.SDK_INT >= 28) {
        val info = pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo ?: return null
        (if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory).firstOrNull()?.toByteArray()
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()?.toByteArray()
    } ?: return null
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(":") { "%02X".format(it) }
}.getOrNull()
