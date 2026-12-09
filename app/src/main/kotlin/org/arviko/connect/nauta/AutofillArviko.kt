package org.arviko.connect.nauta

import android.app.assist.AssistStructure
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.text.InputType
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.arviko.connect.datos.RepositorioNauta

/**
 * ARVIKO como autocompletado de Android, solo para el portal oficial de Nauta: ofrece cada cuenta
 * guardada y rellena usuario y contraseña en la ventana oficial. No guarda nada de lo que se escriba.
 */
class AutofillArviko : AutofillService() {
    override fun onFillRequest(request: FillRequest, cancel: CancellationSignal, callback: FillCallback) {
        val estructura = request.fillContexts.lastOrNull()?.structure ?: return callback.onSuccess(null)
        val paquete = estructura.activityComponent.packageName
        if (!appDeConfianza(paquete)) return callback.onSuccess(null)
        val campos = CamposLogin.buscar(convertir(estructura), paquete) ?: return callback.onSuccess(null)
        CoroutineScope(Dispatchers.IO).launch {
            val respuesta = runCatching { construir(campos) }.getOrNull()
            if (!cancel.isCanceled) callback.onSuccess(respuesta)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun construir(campos: Campos<AutofillId>): FillResponse? {
        val repo = RepositorioNauta.de(this)
        val cuentas = repo.cuentas.first().filter { it.contrasenaIv != null }
        if (cuentas.isEmpty()) return null
        val r = FillResponse.Builder()
        cuentas.forEach { cuenta ->
            // Ilegible: esa cuenta no se ofrece (las demás sí); nada se borra.
            val clave = runCatching { repo.contrasena(cuenta.id) }.getOrNull() ?: return@forEach
            val vista = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
                setTextViewText(android.R.id.text1, "ARVIKO · ${cuenta.alias}")
            }
            val d = Dataset.Builder(vista)
            campos.usuario?.let { d.setValue(it, AutofillValue.forText(cuenta.usuario)) }
            d.setValue(campos.contrasena, AutofillValue.forText(String(clave)))
            clave.fill('\u0000')
            r.addDataset(d.build())
        }
        return r.build()
    }

    /**
     * El nombre del paquete no basta (otra app podría llamarse igual si el navegador real no está
     * instalado): solo apps del sistema o instaladas desde Google Play.
     */
    private fun appDeConfianza(paquete: String): Boolean = runCatching {
        val pm = packageManager
        val info = pm.getApplicationInfo(paquete, 0)
        val sistema = info.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val instalador = if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(paquete).installingPackageName
            else @Suppress("DEPRECATION") pm.getInstallerPackageName(paquete)
        sistema || instalador == "com.android.vending"
    }.getOrDefault(false)

    /** ARVIKO no guarda nada que se escriba en otras apps. */
    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) = callback.onSuccess()

    private fun convertir(e: AssistStructure): Nodo<AutofillId> {
        fun nodo(v: AssistStructure.ViewNode): Nodo<AutofillId> {
            val html = v.htmlInfo
            val atributos = html?.attributes.orEmpty().associate { it.first.lowercase() to it.second }
            val esClave = (v.inputType and InputType.TYPE_MASK_VARIATION).let {
                it == InputType.TYPE_TEXT_VARIATION_PASSWORD || it == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            }
            return Nodo(v.autofillId, v.webDomain, atributos["type"] ?: if (html?.tag.equals("input", true)) "text" else null,
                atributos["name"] ?: atributos["id"], v.autofillHints?.toList().orEmpty(), esClave,
                (0 until v.childCount).map { nodo(v.getChildAt(it)) })
        }
        return Nodo(null, hijos = (0 until e.windowNodeCount).map { nodo(e.getWindowNodeAt(it).rootViewNode) })
    }
}
