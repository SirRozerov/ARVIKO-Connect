package org.arviko.connect.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Elegir un teléfono de la agenda con el selector de Android. No hace falta el permiso de contactos:
 * Android deja leer solo el número que la persona elige.
 */
private class ElegirTelefono : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

private fun leerNumero(c: Context, uri: Uri): String? = runCatching {
    c.contentResolver.query(uri, arrayOf(Phone.NUMBER), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull()

/** Devuelve una función que abre la agenda; [alElegir] recibe el número (o null si se cancela). */
@Composable
fun rememberElegirContacto(alElegir: (String?) -> Unit): () -> Unit {
    val c = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ElegirTelefono()) { uri -> alElegir(uri?.let { leerNumero(c, it) }) }
    return {
        runCatching { lanzador.launch(Unit) }.onFailure { alElegir(null) }
    }
}
