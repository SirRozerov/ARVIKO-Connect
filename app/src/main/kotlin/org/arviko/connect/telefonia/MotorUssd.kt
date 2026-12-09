package org.arviko.connect.telefonia

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

sealed interface RespuestaUssd {
    data class Correcta(val texto: String) : RespuestaUssd
    data class Fallida(val motivo: String) : RespuestaUssd
    /** Sin permiso de Teléfono: la app abre el marcador con el código para que lo envíe la persona. */
    data object SinPermiso : RespuestaUssd
}

/**
 * Envía códigos USSD (*222#…) por la SIM elegida y devuelve el texto de ETECSA.
 * Un solo USSD a la vez por SIM (la red no admite dos), con 30 s de espera como máximo.
 * Solo consultas: este motor no hace transferencias ni compras.
 */
class MotorUssd(private val contexto: Context) {
    private val colas = ConcurrentHashMap<Int, Mutex>()

    fun tienePermiso() = contexto.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    /** Con una llamada en curso, Android no envía el USSD. Se mira sin permisos especiales. */
    fun enLlamada(): Boolean {
        val audio = contexto.getSystemService(AudioManager::class.java) ?: return false
        return audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    suspend fun enviar(subId: Int?, codigo: String): RespuestaUssd {
        if (!tienePermiso()) return RespuestaUssd.SinPermiso
        return colas.getOrPut(subId ?: -1) { Mutex() }.withLock {
            if (enLlamada()) return@withLock RespuestaUssd.Fallida("Hay una llamada en curso. Termínala y vuelve a intentarlo.")
            val base = contexto.getSystemService(TelephonyManager::class.java)
                ?: return@withLock RespuestaUssd.Fallida("Este teléfono no tiene línea móvil.")
            val tm = if (subId != null && subId >= 0) base.createForSubscriptionId(subId) else base
            withTimeoutOrNull(30_000) {
                suspendCancellableCoroutine<RespuestaUssd> { cont -> pedir(tm, codigo, cont) }
            } ?: RespuestaUssd.Fallida("ETECSA no respondió en 30 segundos. Prueba otra vez en un momento.")
        }
    }

    @Suppress("MissingPermission") // comprobado en tienePermiso()
    private fun pedir(tm: TelephonyManager, codigo: String, cont: CancellableContinuation<RespuestaUssd>) {
        val respuesta = object : TelephonyManager.UssdResponseCallback() {
            override fun onReceiveUssdResponse(t: TelephonyManager, pedido: String, texto: CharSequence) {
                if (cont.isActive) cont.resume(RespuestaUssd.Correcta(texto.toString()))
            }

            override fun onReceiveUssdResponseFailed(t: TelephonyManager, pedido: String, fallo: Int) {
                val motivo = when (fallo) {
                    TelephonyManager.USSD_ERROR_SERVICE_UNAVAIL -> "El servicio USSD no está disponible ahora (¿sin cobertura?)."
                    else -> "ETECSA no pudo responder. Prueba otra vez en un momento."
                }
                if (cont.isActive) cont.resume(RespuestaUssd.Fallida(motivo))
            }
        }
        try {
            tm.sendUssdRequest(codigo, respuesta, Handler(Looper.getMainLooper()))
        } catch (e: SecurityException) {
            if (cont.isActive) cont.resume(RespuestaUssd.SinPermiso)
        }
    }
}

/** Abre el marcador con el código escrito (no necesita permisos: la persona pulsa llamar). */
fun abrirMarcador(c: Context, codigo: String) {
    c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(codigo))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * Marca un código de compra (camino del menú *133#, sin la tecla de confirmar) con la SIM elegida.
 * ETECSA responde con su «Marque 1 para confirmar» en la ventana del sistema: la persona confirma allí.
 * Sin permiso de llamadas o si falla, abre el marcador con el código escrito. Devuelve true si se marcó directo.
 */
fun marcarCompra(c: Context, codigo: String, subId: Int?): Boolean {
    val uri = Uri.fromParts("tel", codigo, null)
    if (c.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
        val ok = runCatching {
            val tm = c.getSystemService(android.telecom.TelecomManager::class.java)
            val extras = android.os.Bundle()
            cuentaDeSim(c, subId)?.let { extras.putParcelable(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
            tm.placeCall(uri, extras)
        }.isSuccess
        if (ok) return true
    }
    abrirMarcador(c, codigo)
    return false
}

private fun cuentaDeSim(c: Context, subId: Int?): android.telecom.PhoneAccountHandle? = runCatching {
    if (subId == null || subId < 0 || android.os.Build.VERSION.SDK_INT < 30) return null
    val tm = c.getSystemService(android.telecom.TelecomManager::class.java)
    val tel = c.getSystemService(android.telephony.TelephonyManager::class.java)
    @Suppress("MissingPermission")
    tm.callCapablePhoneAccounts.firstOrNull { tel.getSubscriptionId(it) == subId }
}.getOrNull()
