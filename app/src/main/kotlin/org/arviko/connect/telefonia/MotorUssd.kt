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
    data class Fallida(val motivo: String, val salida: Salida = Salida.REINTENTAR) : RespuestaUssd
    /** Sin permiso de Teléfono: la app abre el marcador con el código para que lo envíe la persona. */
    data object SinPermiso : RespuestaUssd
}

/** Qué puede hacer la persona tras un fallo. */
enum class Salida { REINTENTAR, MARCADOR, AJUSTES_RED, NINGUNA }

/** Cubacel (ETECSA): código de país y red 368-01. */
/**
 * ETECSA contesta a veces «Error Temporal» (sobre todo con consultas muy seguidas). Llega como
 * respuesta normal, así que hay que reconocerla para no guardarla como dato.
 */
fun esErrorTemporal(texto: String): Boolean {
    val t = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()
    return t.length < 120 && ("error temporal" in t || "intente mas tarde" in t || "servicio no disponible" in t)
}

/** Separación mínima entre dos códigos a ETECSA por la misma SIM, y espera antes del único reintento. */
const val SEPARACION_MS = 5_000L
const val ESPERA_REINTENTO_MS = 8_000L
const val ETECSA_OCUPADA = "ETECSA está ocupada ahora mismo. Prueba otra vez en un minuto."
const val ETECSA_SIN_RESPUESTA = "ETECSA no respondió en 30 segundos. Reintenta en 60 s: si no, la nueva consulta choca con la anterior."

fun esCubacel(operador: String?): Boolean = operador.isNullOrEmpty() || operador.startsWith("36801")

/**
 * Envía códigos USSD (*222#…) por la SIM elegida y devuelve el texto de ETECSA.
 * Un solo USSD a la vez por SIM (la red no admite dos), con 30 s de espera como máximo.
 * Solo consultas: este motor no hace transferencias ni compras.
 */
const val SIN_COBERTURA = "Sin cobertura: ahora mismo no hay señal de Cubacel. Prueba cuando tengas señal (o acércate a una ventana)."

/** true solo si Android dice claramente que no hay servicio; si no lo sabe (null), se intenta igual. */
fun sinCobertura(estado: Int?) = estado == android.telephony.ServiceState.STATE_OUT_OF_SERVICE ||
    estado == android.telephony.ServiceState.STATE_POWER_OFF

class MotorUssd(private val contexto: Context) {
    private val colas = ConcurrentHashMap<Int, Mutex>()
    private val ultimoEnvio = ConcurrentHashMap<Int, Long>()

    init { RegistroTecnico.iniciar(contexto) }

    fun tienePermiso() = contexto.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    /** Con una llamada en curso, Android no envía el USSD. Se mira sin permisos especiales. */
    fun enLlamada(): Boolean {
        val audio = contexto.getSystemService(AudioManager::class.java) ?: return false
        return audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    /**
     * Envía un código por la SIM elegida. Una sola petición a la vez por SIM y al menos 5 s entre dos.
     * Si ETECSA contesta «Error Temporal», se reintenta UNA vez a los 8 s (solo si [reintentar]: nunca
     * en transferencias), y si vuelve a pasar se devuelve un fallo con mensaje claro.
     */
    suspend fun enviar(subId: Int?, codigo: String, reintentar: Boolean = true): RespuestaUssd {
        if (!tienePermiso()) return RespuestaUssd.SinPermiso
        val clave = subId ?: -1
        return colas.getOrPut(clave) { Mutex() }.withLock {
            var r = enviarUnaVez(subId, codigo, clave)
            if (reintentar && r is RespuestaUssd.Correcta && esErrorTemporal(r.texto)) {
                kotlinx.coroutines.delay(ESPERA_REINTENTO_MS)
                r = enviarUnaVez(subId, codigo, clave)
            }
            if (r is RespuestaUssd.Correcta && esErrorTemporal(r.texto)) RespuestaUssd.Fallida(ETECSA_OCUPADA) else r
        }
    }

    private suspend fun enviarUnaVez(subId: Int?, codigo: String, clave: Int): RespuestaUssd {
        // Tras abrir una compra, la ventana de ETECSA espera el «1»: ningún código hasta que pase.
        val compra = compraAbiertaHasta - android.os.SystemClock.elapsedRealtime()
        if (compra > 0) kotlinx.coroutines.delay(compra)
        val espera = (ultimoEnvio[clave] ?: 0L) + SEPARACION_MS - android.os.SystemClock.elapsedRealtime()
        if (espera > 0) kotlinx.coroutines.delay(espera)
        try { return enviarAhora(subId, codigo) } finally { ultimoEnvio[clave] = android.os.SystemClock.elapsedRealtime() }
    }

    private suspend fun enviarAhora(subId: Int?, codigo: String): RespuestaUssd {
        if (enLlamada()) return RespuestaUssd.Fallida("Hay una llamada en curso. Termínala y vuelve a intentarlo.")
        val base = contexto.getSystemService(TelephonyManager::class.java)
            ?: return RespuestaUssd.Fallida("Este teléfono no tiene línea móvil.", Salida.NINGUNA)
        val tm = if (subId != null && subId >= 0) base.createForSubscriptionId(subId) else base
        antesDeEnviar(tm)?.let { return it }
        RegistroTecnico.anotar("consulta", "${RegistroTecnico.tapar(codigo)} | sendUssdRequest | SIM ${subId ?: "por defecto"}")
        val r0 = withTimeoutOrNull(30_000) {
            suspendCancellableCoroutine<RespuestaUssd> { cont -> pedir(tm, codigo, cont) }
        }
        // Sin respuesta, la sesión con ETECSA puede seguir abierta un rato: se anota para que no se compre encima.
        RegistroTecnico.ussdTerminada(contesto = r0 is RespuestaUssd.Correcta)
        RegistroTecnico.anotar("respuesta", when (r0) {
            is RespuestaUssd.Correcta -> "contestó (${r0.texto.length} letras)" + if (r0.texto.contains("no v", true)) " «no válida»" else ""
            null -> "sin respuesta en 30 s"
            else -> "falló"
        })
        val r = r0 ?: RespuestaUssd.Fallida(ETECSA_SIN_RESPUESTA)
        return if (r is RespuestaUssd.Fallida && !esCubacel(tm.simOperator))
            RespuestaUssd.Fallida("Esta SIM no parece de Cubacel (ETECSA). Las consultas de ARVIKO solo funcionan con Cubacel.", Salida.NINGUNA)
        else r
    }

    /** Sin SIM o en modo avión no tiene sentido esperar 30 s: se dice ya y cómo arreglarlo. */
    private fun antesDeEnviar(tm: TelephonyManager): RespuestaUssd.Fallida? {
        val avion = android.provider.Settings.Global.getInt(contexto.contentResolver, android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        if (avion) return RespuestaUssd.Fallida("Tienes el modo avión activado. Desactívalo para consultar.", Salida.AJUSTES_RED)
        // Sin cobertura: no se lanza el USSD (fallaría tras esperar); se dice claro.
        val servicio = runCatching { @Suppress("MissingPermission") tm.serviceState?.state }.getOrNull()
        if (sinCobertura(servicio)) return RespuestaUssd.Fallida(SIN_COBERTURA, Salida.REINTENTAR)
        return when (tm.simState) {
            TelephonyManager.SIM_STATE_ABSENT -> RespuestaUssd.Fallida("No hay SIM en esta ranura. Pon tu SIM Cubacel o elige la otra.", Salida.NINGUNA)
            TelephonyManager.SIM_STATE_PIN_REQUIRED, TelephonyManager.SIM_STATE_PUK_REQUIRED ->
                RespuestaUssd.Fallida("La SIM está bloqueada. Desbloquéala con su PIN y vuelve a intentarlo.", Salida.NINGUNA)
            else -> null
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
                    TelephonyManager.USSD_ERROR_SERVICE_UNAVAIL ->
                        RespuestaUssd.Fallida(SIN_COBERTURA, Salida.REINTENTAR)
                    else -> RespuestaUssd.Fallida("ETECSA no pudo responder. Prueba otra vez o desde el marcador.", Salida.MARCADOR)
                }
                if (cont.isActive) cont.resume(motivo)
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
    abrirSeguro(c, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(codigo))), "Este teléfono no tiene marcador para enviar el código.")
}

/** Abre otra app; si no hay ninguna que pueda, lo dice en vez de cerrarse o no hacer nada. */
fun abrirSeguro(c: Context, i: Intent, siNoHay: String) {
    try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (_: android.content.ActivityNotFoundException) { android.widget.Toast.makeText(c, siNoHay, android.widget.Toast.LENGTH_LONG).show() }
    catch (_: SecurityException) { android.widget.Toast.makeText(c, siNoHay, android.widget.Toast.LENGTH_LONG).show() }
}

/**
 * Marca un código de compra (camino del menú *133#, sin la tecla de confirmar) con la SIM elegida.
 * ETECSA responde con su «Marque 1 para confirmar» en la ventana del sistema: la persona confirma allí.
 * Sin permiso de llamadas o si falla, abre el marcador con el código escrito. Devuelve true si se marcó directo.
 */
/** Hasta cuándo (elapsedRealtime) puede seguir abierta la ventana «Marque 1» de una compra. */
@Volatile var compraAbiertaHasta = 0L
const val VENTANA_COMPRA_MS = 60_000L

fun marcarCompra(c: Context, codigo: String, subId: Int?, accion: String = "compra"): Boolean {
    compraAbiertaHasta = android.os.SystemClock.elapsedRealtime() + VENTANA_COMPRA_MS
    // También en disco: vale aunque Android cierre ARVIKO (lo comprueba cada ruta antes de llegar aquí).
    VentanaEtecsa.abrir(c)
    return marcarDirecto(c, codigo, subId, accion)
}

/** ¿Puede seguir abierta una ventana de ETECSA (compra, transferencia, adelanto) esperando respuesta? */
fun compraAbierta(): Boolean = compraAbiertaHasta > android.os.SystemClock.elapsedRealtime()

/**
 * Si hace poco hubo una consulta USSD, la sesión con ETECSA puede seguir abierta y el código de compra
 * llegaría como respuesta a ella («Opción no válida»). Devuelve cuántos segundos esperar, o 0.
 */
fun esperaAntesDeMarcar(): Long {
    val hace = RegistroTecnico.haceUssd() ?: return 0
    val minimo = if (RegistroTecnico.ultimaUssdSinRespuesta) 60L else 4L
    return (minimo - hace).coerceAtLeast(0)
}

/**
 * Llama (o marca un código) con la SIM elegida: con permiso de llamadas, directo; sin él o si falla,
 * el marcador con el número escrito. No pasa por la cola USSD. Devuelve true si se llamó directo.
 */
fun marcarDirecto(c: Context, codigo: String, subId: Int?, accion: String = "llamada"): Boolean {
    RegistroTecnico.iniciar(c)
    val uri = Uri.fromParts("tel", codigo, null)
    val hace = RegistroTecnico.haceUssd()?.let { "última consulta hace $it s" + if (RegistroTecnico.ultimaUssdSinRespuesta) " (sin respuesta)" else "" }
        ?: "sin consultas antes"
    val tapado = RegistroTecnico.tapar(codigo)
    if (c.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
        val cuenta = cuentaDeSim(c, subId)
        // Con dos SIM y sin saber cuál es la elegida, placeCall iría por la SIM por defecto (quizá la otra
        // línea): mejor el marcador, donde la persona ve y elige la SIM.
        if (cuenta == null && variasSims(c)) {
            RegistroTecnico.anotar(accion, "$tapado | marcador (no se halló la SIM ${subId ?: "-"}) | $hace")
            abrirMarcador(c, codigo)
            return false
        }
        val ok = runCatching {
            val tm = c.getSystemService(android.telecom.TelecomManager::class.java)
            val extras = android.os.Bundle()
            cuenta?.let { extras.putParcelable(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
            tm.placeCall(uri, extras)
        }
        RegistroTecnico.anotar(accion, "$tapado | placeCall ${uri.encodedSchemeSpecificPart.let(RegistroTecnico::tapar)} | " +
            "SIM ${subId ?: "-"} ${if (cuenta != null) "con cuenta" else "por defecto"} | $hace" +
            (ok.exceptionOrNull()?.let { " | error ${it.javaClass.simpleName}" } ?: ""))
        if (ok.isSuccess) return true
    } else RegistroTecnico.anotar(accion, "$tapado | marcador (sin permiso de llamadas) | $hace")
    abrirMarcador(c, codigo)
    return false
}

@Suppress("MissingPermission")
private fun variasSims(c: Context): Boolean = runCatching {
    c.getSystemService(android.telecom.TelecomManager::class.java).callCapablePhoneAccounts.size > 1
}.getOrElse {
    // Sin permiso para listarlas: se pregunta a la telefonía cuántas ranuras activas hay.
    @Suppress("DEPRECATION") (c.getSystemService(TelephonyManager::class.java)?.phoneCount ?: 1) > 1
}

private fun cuentaDeSim(c: Context, subId: Int?): android.telecom.PhoneAccountHandle? = runCatching {
    if (subId == null || subId < 0 || android.os.Build.VERSION.SDK_INT < 30) return null
    val tm = c.getSystemService(android.telecom.TelecomManager::class.java)
    val tel = c.getSystemService(android.telephony.TelephonyManager::class.java)
    @Suppress("MissingPermission")
    tm.callCapablePhoneAccounts.firstOrNull { tel.getSubscriptionId(it) == subId }
}.getOrNull()
