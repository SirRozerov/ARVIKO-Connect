package org.arviko.connect.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.flow.first
import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.ui.Modifier
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.arviko.connect.core.catalog.CodigoUssd
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.datos.RecargaApuntada
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.Alertas
import org.arviko.connect.datos.AvisoRecarga
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.widget.WidgetSaldo
import org.arviko.connect.telefonia.Sim
import org.arviko.connect.telefonia.Sims
import org.arviko.connect.telefonia.abrirMarcador
import java.time.LocalDate

/** Código del catálogo → tipo de consulta (null si no es una consulta que ARVIKO guarde). */
fun CodigoUssd.tipoConsulta(): TipoConsulta? = when (id) {
    "saldo" -> TipoConsulta.SALDO
    "bono" -> TipoConsulta.BONO
    "datos" -> TipoConsulta.DATOS
    "voz" -> TipoConsulta.VOZ
    "sms" -> TipoConsulta.SMS
    "amigos" -> TipoConsulta.AMIGOS
    "validacion" -> TipoConsulta.VALIDACION
    "proxima_recarga" -> TipoConsulta.PROXIMA_RECARGA
    else -> null
}

/**
 * Estado de la parte de teléfono, compartido por todas las pestañas: SIM elegida, consultas en curso,
 * últimas respuestas guardadas y cómo reacciona ARVIKO (cargando, éxito, error).
 */
class Telefonia internal constructor(
    private val contexto: Context,
    private val repo: RepositorioConsultas,
    private val alcance: CoroutineScope,
) {
    var sims by mutableStateOf(Sims.lista(contexto)); private set
    var sim by mutableStateOf(Sims.elegida(contexto, sims)); private set
    var enCurso by mutableStateOf<TipoConsulta?>(null); private set
    var mascota by mutableStateOf<EstadoMascota?>(null); private set
    /** Sube con cada recarga confirmada: la pantalla lo usa para lanzar el confeti una vez. */
    var fiesta by mutableStateOf(0); private set
    private fun celebrar(logro: org.arviko.connect.datos.Logro) {
        mascota = EstadoMascota.CELEBRA; fiesta++
        org.arviko.connect.datos.Logros.conseguir(contexto, logro)
    }
    /** Hasta cuándo (elapsedRealtime) no sale ninguna consulta porque ETECSA sigue con la operación anterior. */
    var esperaHasta by mutableStateOf(0L); private set
    fun segundosDeEspera(reloj: Long = android.os.SystemClock.elapsedRealtime()): Long =
        ((esperaHasta - reloj).coerceAtLeast(0L) + 999) / 1000
    fun revisarEspera(reloj: Long = android.os.SystemClock.elapsedRealtime()) {
        val ms = org.arviko.connect.telefonia.VentanaEtecsa.restanteMs(contexto, reloj = reloj)
        esperaHasta = if (ms > 0) reloj + ms else 0L
    }
    /** 0 = nada; 1 = enviando; 2 = ETECSA respondió; 3 = guardado. Solo para enseñar el progreso. */
    var paso by mutableStateOf(0); private set
    var resultado by mutableStateOf<ResultadoConsulta?>(null); internal set
    internal var pendiente by mutableStateOf<Pair<TipoConsulta, String>?>(null)
    internal var pedirPermiso: () -> Unit = {}

    val hayVariasRanuras get() = Sims.ranuras(contexto) > 1
    val puedeListarSims get() = Sims.puedeListar(contexto)

    fun refrescarSims() { sims = Sims.lista(contexto); sim = Sims.elegida(contexto, sims) }
    fun elegir(s: Sim) { Sims.elegir(contexto, s); sim = s; alCambiarDatos() }

    private suspend fun revisarAlertas(tipo: TipoConsulta, texto: String) {
        val p = principalDe(tipo, texto) ?: return
        val dinero = p.cantidad as? org.arviko.connect.core.model.Cantidad.Dinero
        if (tipo == TipoConsulta.SALDO && dinero != null) Alertas.revisarSaldo(contexto, dinero.centimos)
        // El último plan comprado de ese tipo: el aviso trae «Renovar» (abre la confirmación de ARVIKO, nunca compra solo).
        val renovar = planParaRenovar(tipo)
        if (tipo != TipoConsulta.SALDO) p.vence?.let { Alertas.programarVencimiento(contexto, tipo, it, renovar = renovar) }
        else Alertas.lineaActivaHasta(texto)?.let { Alertas.programarVencimiento(contexto, TipoConsulta.SALDO, it) }
        val datos = p.cantidad as? org.arviko.connect.core.model.Cantidad.Datos
        if (tipo == TipoConsulta.DATOS && datos != null) Alertas.revisarDatos(contexto, datos.bytes, renovar)
    }

    private suspend fun planParaRenovar(tipo: TipoConsulta): String? {
        val planes = org.arviko.connect.core.catalog.CargadorCatalogo.incluido().planes.filter(::seCompraAqui).associateBy { it.id }
        val compras = runCatching { repo.compras(sim?.subId ?: -1).first() }.getOrDefault(emptyList())
        return compras.sortedByDescending { it.fechaMs }.firstOrNull { c ->
            val k = planes[c.productoId]?.contenido ?: return@firstOrNull false
            when (tipo) {
                TipoConsulta.DATOS, TipoConsulta.BONO -> k.datosMb != null
                TipoConsulta.VOZ -> k.vozMin != null
                TipoConsulta.SMS -> k.sms != null
                else -> false
            }
        }?.productoId
    }

    /** Widget y aviso de recarga siguen a los datos guardados. */
    private fun alCambiarDatos() {
        WidgetSaldo.actualizar(contexto)
        AvisoRecarga.reprogramar(contexto)
    }

    fun consultar(tipo: TipoConsulta, codigo: String) = consultarSeguidas(listOf(tipo to codigo))

    /**
     * Varias consultas una detrás de otra (ETECSA solo atiende una a la vez); para si una falla.
     * [calladas]: van detrás para completar datos y no tapan el aviso de la consulta que pidió la persona.
     */
    fun consultarSeguidas(lista: List<Pair<TipoConsulta, String>>, calladas: Set<TipoConsulta> = emptySet()) {
        if (enCurso != null || lista.isEmpty()) return
        // Con la ventana de ETECSA de una operación de dinero abierta, ninguna consulta sale.
        revisarEspera()
        if (esperaHasta != 0L) return
        enCurso = lista.first().first; mascota = EstadoMascota.CARGANDO
        alcance.launch {
            var seguir = true
            for ((i, par) in lista.withIndex()) { if (seguir) seguir = ejecutar(par.first, par.second, callada = i > 0 && par.first in calladas) }
            delay(1800); if (enCurso == null) paso = 0
            if (pendiente == null) { delay(3500); if (enCurso == null) mascota = null }
        }
    }

    private suspend fun ejecutar(tipo: TipoConsulta, codigo: String, callada: Boolean = false): Boolean {
        val subId = sim?.subId ?: -1
        enCurso = tipo; if (!callada) mascota = EstadoMascota.CARGANDO
        // Si algo lanza, enCurso quedaría puesto y todos los botones de consulta dejarían de responder.
        paso = 1
        var antes: ConsultaGuardada? = null
        val r = try {
            if (tipo == TipoConsulta.SALDO) antes = repo.ultima(subId, tipo)
            repo.consultar(subId, tipo, codigo)
        }
            catch (e: kotlinx.coroutines.CancellationException) { enCurso = null; mascota = null; throw e }
            catch (e: Exception) {
                org.arviko.connect.telefonia.RegistroTecnico.anotar("consulta", "error ${e.javaClass.simpleName}")
                RespuestaUssd.Fallida("No se pudo enviar la consulta. Vuelve a intentarlo.")
            }
        enCurso = null
        paso = if (r is RespuestaUssd.Correcta) 3 else if (r is RespuestaUssd.Fallida) 2 else 0
        if (callada) {
            if (r is RespuestaUssd.Correcta) { revisarAlertas(tipo, r.texto); alCambiarDatos() }
            else org.arviko.connect.telefonia.RegistroTecnico.anotar("consulta", "${tipo.name} detrás: sin respuesta útil")
            return seguirCola(r)
        }
        when (r) {
            is RespuestaUssd.Correcta -> {
                mascota = EstadoMascota.EXITO
                if (tipo == TipoConsulta.SALDO) olvidarSaldoPorVer()
                val subio = tipo == TipoConsulta.SALDO && saldoSubio(antes?.respuesta, r.texto)
                resultado = ResultadoConsulta(tipo, true,
                    if (subio) "¡Recargaste! " + mensajeConsulta(tipo, r.texto) else mensajeConsulta(tipo, r.texto), r.texto, celebrar = subio)
                if (tipo == TipoConsulta.SALDO) org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.PRIMERA_CONSULTA)
                org.arviko.connect.datos.Logros.contarConsulta(contexto)
                if (subio) celebrar(org.arviko.connect.datos.Logro.PRIMERA_RECARGA)
                revisarAlertas(tipo, r.texto)
                alCambiarDatos()
            }
            is RespuestaUssd.Fallida -> {
                mascota = EstadoMascota.ERROR
                resultado = ResultadoConsulta(tipo, false, "No se pudo consultar", r.motivo, salida = r.salida, codigo = codigo)
            }
            RespuestaUssd.SinPermiso -> { mascota = null; pendiente = tipo to codigo }
        }
        return seguirCola(r)
    }

    /** Sin permiso: el marcador con el código (la respuesta de ETECSA la verá la persona en pantalla). */
    internal fun alMarcador(codigo: String) = abrirMarcador(contexto, codigo)

    /** Código de consulta en el marcador (sin dinero de por medio). */
    fun marcar(codigo: String) = abrirMarcador(contexto, codigo)

    /**
     * Menús de ETECSA donde se mueve dinero (*234#, recarga): no se abren con otra ventana abierta, y
     * abrirlos cuenta como operación (abren la ventana). Devuelve el aviso, o null si se abrió.
     */
    fun marcarMenuDinero(codigo: String, ahora: Long = System.currentTimeMillis()): String? {
        val motivo = when {
            enCurso != null -> "Espera a que termine la consulta en curso."
            transfiriendo -> "Hay una transferencia en marcha. Termínala primero."
            ventanaAbierta(ahora) -> textoVentana
            org.arviko.connect.telefonia.esperaAntesDeMarcar() > 0 -> esperaTexto()
            else -> null
        }
        if (motivo != null) return motivo
        abrirVentana(ahora)
        abrirMarcador(contexto, codigo)
        return null
    }

    /** *99 o #31# con el número: llamada con la SIM elegida (no usa la cola de códigos). */
    fun llamar(codigo: String) = org.arviko.connect.telefonia.marcarDirecto(contexto, codigo, sim?.subId)

    var transfiriendo by mutableStateOf(false); private set
    var resultadoTransferencia by mutableStateOf<ResultadoTransferencia?>(null)
    // Los bloqueos de 30 s se guardan en disco: girar el teléfono o que Android cierre la app no los borra.
    private val bloqueos = contexto.getSharedPreferences("bloqueo_dinero", android.content.Context.MODE_PRIVATE)
    private var ultimaTransferenciaMs: Long
        get() = bloqueos.getLong("transferencia", 0L)
        set(v) { marcarBloqueo("transferencia", v) }

    /** Guarda la hora del reloj Y el tiempo desde el encendido: cambiar la hora del teléfono no salta el bloqueo. */
    private fun marcarBloqueo(clave: String, ahora: Long) {
        bloqueos.edit().putLong(clave, ahora).putLong("${clave}_arranque", android.os.SystemClock.elapsedRealtime())
            .putInt("${clave}_encendido", encendido()).commit()
    }

    private fun encendido(): Int = runCatching {
        android.provider.Settings.Global.getInt(contexto.contentResolver, android.provider.Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)

    /** ¿Hubo una operación [clave] hace menos de 30 s? Por el reloj o, en el mismo encendido, por el tiempo real. */
    private fun bloqueado(clave: String, ahora: Long, duracion: Long = 30_000): Boolean {
        val antes = bloqueos.getLong(clave, 0L)
        if (antes == 0L) return false
        if (antes != 0L && ahora - antes in -600_000 until duracion) return true
        val mismoEncendido = bloqueos.getInt("${clave}_encendido", -2) == encendido()
        val desde = android.os.SystemClock.elapsedRealtime() - bloqueos.getLong("${clave}_arranque", Long.MIN_VALUE / 2)
        return mismoEncendido && desde in 0 until duracion
    }

    /**
     * Ventana de ETECSA abierta: tras CUALQUIER operación de dinero (compra, transferencia, recarga o
     * adelanto) ETECSA puede seguir esperando respuesta durante 60 s. Mientras tanto no se abre otra
     * operación ni se consulta nada. Se guarda en disco: sobrevive si Android cierra ARVIKO.
     */
    private fun abrirVentana(ahora: Long) = org.arviko.connect.telefonia.VentanaEtecsa.abrir(contexto, ahora)
    fun ventanaAbierta(ahora: Long = System.currentTimeMillis()): Boolean = org.arviko.connect.telefonia.VentanaEtecsa.abierta(contexto, ahora)
    private val textoVentana = org.arviko.connect.telefonia.VentanaEtecsa.TEXTO

    /**
     * Envía la transferencia por la SIM elegida. El PIN solo vive en [pin] y se borra al terminar:
     * nunca va a disco, historial, copia ni registro. Un intento por toque y como mucho uno cada 30 s.
     * Sin permiso «Teléfono», devuelve false (la pantalla ofrece el menú oficial).
     */
    /** Envía la transferencia. Devuelve null si se abrió la ventana de ETECSA, o el motivo por el que no. */
    fun transferir(numero: String, montoCup: Long, pin: CharArray, ahora: Long = System.currentTimeMillis()): String? {
        val codigo = codigoTransferencia(numero, pin, montoCup)
        pin.fill('0')
        val motivo = when {
            codigo == null -> "Revisa el número (8 cifras, empieza por 5 o 6), el monto y el PIN (4 a 8 cifras)."
            transfiriendo -> "Ya hay una transferencia en marcha."
            enCurso != null -> "Espera a que termine la consulta en curso y vuelve a tocar «Transferir»."
            bloqueado("transferencia", ahora) -> "Espera 30 segundos entre una transferencia y otra."
            ventanaAbierta(ahora) -> textoVentana
            org.arviko.connect.telefonia.esperaAntesDeMarcar() > 0 -> esperaTexto()
            else -> null
        }
        if (motivo != null || codigo == null) return motivo
        ultimaTransferenciaMs = ahora
        refrescarDesde = ahora
        abrirVentana(ahora)
        val subId = sim?.subId ?: -1
        val oculto = numeroOculto(numero)
        // Por la ventana del sistema (como las compras): tel:*234*1*NUMERO*PIN*MONTO# con la SIM elegida;
        // sin permiso de llamadas, el marcador. El código vive solo aquí, en memoria.
        val directo = org.arviko.connect.telefonia.marcarCompra(contexto, codigo, sim?.subId)
        // Por si el teléfono no enseña la ventana: el código queda SOLO en memoria hasta cerrar el aviso.
        codigoPendiente?.fill('0'); codigoPendiente = if (directo) codigo.toCharArray() else null
        resultadoTransferencia = ResultadoTransferencia(true, "Mira la ventana de ETECSA",
            if (directo) "ETECSA te dirá si la transferencia de $montoCup CUP a $oculto se hizo. Si te pide confirmar, escribe 1 y pulsa Enviar."
            else "Se abrió el marcador: pulsa llamar para enviar la transferencia de $montoCup CUP a $oculto.", "")
        alcance.launch {
            repo.apuntarCompra(org.arviko.connect.datos.CompraApuntada(subId = subId, productoId = TRANSFERENCIA,
                nombre = "Transferencia a $oculto", centimos = montoCup * 100, fechaMs = ahora))
            org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.PRIMERA_TRANSFERENCIA)
        }
        return null
    }

    private var codigoPendiente: CharArray? = null
    val hayPlanB get() = codigoPendiente != null

    /** «No salió la ventana»: el mismo código en el marcador (la persona pulsa llamar). Luego se borra. */
    fun transferenciaAlMarcador() {
        codigoPendiente?.let { abrirMarcador(contexto, String(it)); it.fill('0') }
        codigoPendiente = null; resultadoTransferencia = null
    }

    fun cerrarTransferencia() { codigoPendiente?.fill('0'); codigoPendiente = null; resultadoTransferencia = null }

    /** Cambiar la clave de transferencia: *234*2*VIEJA*NUEVA# por la ventana del sistema. Las claves se borran al momento. */
    fun cambiarClave(vieja: CharArray, nueva: CharArray): Boolean {
        val codigo = codigoCambioClave(vieja, nueva)
        vieja.fill('0'); nueva.fill('0')
        if (codigo == null || enCurso != null || transfiriendo || ventanaAbierta() ||
            org.arviko.connect.telefonia.esperaAntesDeMarcar() > 0) return false
        org.arviko.connect.telefonia.marcarCompra(contexto, codigo, sim?.subId, "cambio de clave")
        return true
    }

    /**
     * Recarga con el código de la tarjeta, enviado por la SIM elegida. El código solo vive en memoria y
     * se borra; nunca se guarda ni se reintenta. Si ETECSA confirma importe, se apunta la recarga.
     * Devuelve null si se envió, o por qué no.
     */
    fun recargar(codigo: CharArray, ahora: Long = System.currentTimeMillis()): String? {
        val ussd = codigoRecarga(codigo)
        codigo.fill('0')
        val motivo = when {
            ussd == null -> "Revisa el código de la tarjeta."
            transfiriendo -> "Hay una operación en marcha. Espera a que termine."
            enCurso != null -> "Espera a que termine la consulta en curso y vuelve a tocar «Recargar»."
            bloqueado("transferencia", ahora) -> "Espera 30 segundos antes de volver a intentarlo."
            ventanaAbierta(ahora) -> textoVentana
            org.arviko.connect.telefonia.esperaAntesDeMarcar() > 0 -> esperaTexto()
            else -> null
        }
        if (motivo != null || ussd == null) return motivo
        ultimaTransferenciaMs = ahora
        refrescarDesde = ahora
        abrirVentana(ahora)
        transfiriendo = true; mascota = EstadoMascota.CARGANDO
        val subId = sim?.subId ?: -1
        alcance.launch {
            val r = try { repo.transferir(subId, ussd) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { RespuestaUssd.Fallida("No se pudo enviar la recarga. Consulta tu saldo antes de repetirla.") }
                finally { transfiriendo = false }
            val res = when (r) {
                is RespuestaUssd.Correcta -> interpretarRecarga(r.texto)
                is RespuestaUssd.Fallida -> ResultadoTransferencia(false, "No se pudo enviar", r.motivo, "")
                RespuestaUssd.SinPermiso -> ResultadoTransferencia(false, "Falta el permiso «Teléfono»",
                    "Dalo en Más → Alertas y permisos para recargar desde ARVIKO.", "")
            }
            resultadoTransferencia = res
            mascota = if (res.exito) EstadoMascota.EXITO else EstadoMascota.ERROR
            if (res.exito) celebrar(org.arviko.connect.datos.Logro.PRIMERA_RECARGA)
            val importe = (r as? RespuestaUssd.Correcta)?.let { org.arviko.connect.core.parser.ParserSms.leer(it.texto).importeCentimos }
            if (res.exito && importe != null && importe >= 100) {
                repo.anotarRecarga(subId, java.time.LocalDate.now(), importe / 100); alCambiarDatos()
            }
            delay(3500); if (enCurso == null) mascota = null
        }
        return null
    }

    /** Momento de la última compra enviada: evita el doble toque (una compra cada 30 s). */
    var ultimaCompraMs: Long
        get() = bloqueos.getLong("compra", 0L)
        private set(v) { marcarBloqueo("compra", v) }

    /**
     * Un toque = una compra: marca el código (ETECSA pedirá «Marque 1») y la apunta en el registro.
     * Sin reintentos ni consultas automáticas detrás.
     */
    /**
     * Abre la compra con la SIM elegida. Devuelve null si se envió, o por qué no (para decirlo tal cual).
     * Con una consulta en marcha o recién terminada, la sesión USSD puede seguir abierta y el código
     * llegaría como respuesta a ella: ETECSA contestaría «Opción no válida». Primero se espera.
     */
    fun comprar(productoId: String, nombre: String, centimos: Long, codigo: String, ahora: Long = System.currentTimeMillis()): String? {
        val motivo = when {
            enCurso != null -> "Espera a que termine la consulta en curso y vuelve a tocar «Comprar»."
            transfiriendo -> "Hay una transferencia en marcha. Termínala primero."
            bloqueado("compra", ahora) -> "Espera 30 segundos entre una compra y otra."
            ventanaAbierta(ahora) -> textoVentana
            org.arviko.connect.telefonia.esperaAntesDeMarcar() > 0 -> esperaTexto()
            else -> null
        }
        if (motivo != null) return motivo
        ultimaCompraMs = ahora
        refrescarDesde = ahora
        abrirVentana(ahora)
        val subId = sim?.subId
        org.arviko.connect.telefonia.marcarCompra(contexto, codigo, subId)
        alcance.launch {
            repo.apuntarCompra(
                org.arviko.connect.datos.CompraApuntada(subId = subId ?: -1, productoId = productoId, nombre = nombre, centimos = centimos, fechaMs = ahora))
            org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.PRIMERA_COMPRA)
            // Sin consulta de saldo automática: si la ventana de ETECSA sigue abierta esperando el «1»,
            // otro código podría llegar como respuesta («Opción no válida»).
        }
        return null
    }

    /* ---------- Saldo al día tras una operación (mejora 4) ---------- */

    /** Momento de la última compra, transferencia o adelanto enviados (0 = nada pendiente de comprobar). */
    private var refrescarDesde: Long
        get() = bloqueos.getLong("refrescar", 0L)
        set(v) { bloqueos.edit().putLong("refrescar", v).apply() }

    // Decisión de Roz (10 dic 2026): ARVIKO nunca lanza un USSD sola. En Cuba cada consulta baja el
    // teléfono a 3G y corta los datos, así que tras una operación solo se ofrece el botón.
    var saldoPorVer by mutableStateOf(false); private set

    fun alVolver(ahora: Long = System.currentTimeMillis()) {
        val desde = refrescarDesde
        if (desde != 0L && (ahora - desde > 30 * 60_000L || ahora < desde - 600_000)) refrescarDesde = 0L
        saldoPorVer = refrescarDesde != 0L
    }

    fun olvidarSaldoPorVer() { refrescarDesde = 0L; saldoPorVer = false }

    /* ---------- Adelanta Saldo (mejora 11) ---------- */

    var ultimoAdelantoMs: Long
        get() = bloqueos.getLong("adelanto", 0L)
        private set(v) { marcarBloqueo("adelanto", v) }

    /**
     * Abre el «Adelanta Saldo» de ETECSA (*234*3*1#) con la SIM elegida. ETECSA pregunta la cantidad
     * («25 o 50») y la persona la escribe y pulsa ENVIAR: ARVIKO no envía la cantidad por su cuenta
     * (el código encadenado está desactivado hasta comprobarlo en un teléfono). Null si se abrió.
     */
    fun adelantarSaldo(cup: Int, ahora: Long = System.currentTimeMillis()): String? {
        val codigo = codigoAdelanto(cup) ?: return "Elige 25 o 50 CUP."
        val motivo = when {
            enCurso != null -> "Espera a que termine la consulta en curso."
            transfiriendo -> "Hay una transferencia en marcha. Termínala primero."
            bloqueado("adelanto", ahora) -> "Espera 30 segundos antes de pedir otro adelanto."
            ventanaAbierta(ahora) -> textoVentana
            org.arviko.connect.telefonia.esperaAntesDeMarcar() > 0 -> esperaTexto()
            else -> null
        }
        if (motivo != null) return motivo
        ultimoAdelantoMs = ahora
        refrescarDesde = ahora
        abrirVentana(ahora)
        org.arviko.connect.telefonia.marcarCompra(contexto, codigo, sim?.subId, "adelanto")
        return null
    }

    /** Hace menos de 30 s (o el reloj fue hacia atrás: por si acaso, también cuenta como reciente si fue hace poco). */
    private fun reciente(ahora: Long, antes: Long) = antes != 0L && ahora - antes in -600_000 until 30_000

    private fun esperaTexto(): String {
        val s = org.arviko.connect.telefonia.esperaAntesDeMarcar()
        return "ETECSA aún tiene abierta la consulta anterior. Espera $s segundos y vuelve a tocar."
    }

    fun cerrarAviso() { resultado = null }

    @Composable fun ultimas(): State<List<ConsultaGuardada>> =
        remember(sim) { repo.ultimas(sim?.subId ?: -1) }.collectAsState(emptyList())

    @Composable fun historial(): State<List<ConsultaGuardada>> =
        remember(sim) { repo.historial(sim?.subId ?: -1) }.collectAsState(emptyList())

    @Composable fun compras(): State<List<org.arviko.connect.datos.CompraApuntada>> =
        remember(sim) { repo.compras(sim?.subId ?: -1) }.collectAsState(emptyList())

    @Composable fun recargas(): State<List<RecargaApuntada>> =
        remember(sim) { repo.recargas(sim?.subId ?: -1) }.collectAsState(emptyList())

    fun anotarRecarga(dia: LocalDate, importe: Long) = alcance.launch {
        repo.anotarRecarga(sim?.subId ?: -1, dia, importe); alCambiarDatos()
        org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.PRIMERA_RECARGA)
    }
    fun borrarRecarga(id: Long) = alcance.launch { repo.borrarRecarga(id); alCambiarDatos() }
}

/** Aviso tras una consulta: [mensaje] arriba; [respuesta] (de ETECSA, o el motivo del error) con un toque. */
data class ResultadoConsulta(val tipo: TipoConsulta, val correcto: Boolean, val mensaje: String, val respuesta: String,
    val celebrar: Boolean = false, val salida: org.arviko.connect.telefonia.Salida? = null, val codigo: String? = null,
    val cuando: Long = System.nanoTime())

/** productoId con que se apuntan las transferencias en el registro. */
const val TRANSFERENCIA = "transferencia"

val LocalTelefonia = staticCompositionLocalOf<Telefonia?> { null }

/** Sobrevive al giro del teléfono: si se cancelara, se perdería la respuesta de ETECSA a una recarga ya enviada. */
internal class TelefoniaRetenida(app: android.app.Application) : androidx.lifecycle.ViewModel() {
    val telefonia = Telefonia(app, RepositorioConsultas.de(app), viewModelScope)
}

// Con fábrica propia: la de Android guarda para siempre la primera Application, y en las pruebas sería la de otra prueba.
internal fun telefoniaRetenida(actividad: androidx.activity.ComponentActivity): Telefonia =
    androidx.lifecycle.ViewModelProvider(actividad, viewModelFactory { initializer { TelefoniaRetenida(actividad.application) } })[TelefoniaRetenida::class.java].telefonia

@Composable
fun ConTelefonia(contenido: @Composable () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val actividad = androidx.activity.compose.LocalActivity.current as? androidx.activity.ComponentActivity
    val t = remember(actividad) {
        actividad?.let(::telefoniaRetenida)
            ?: Telefonia(contexto, RepositorioConsultas.de(contexto), alcance)
    }
    // Borra los «Error Temporal» que versiones anteriores guardaron como si fueran datos.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { RepositorioConsultas.de(contexto).limpiarErrores() } }
    }
    // El permiso de Teléfono puede concederse en los ajustes de Android: al volver, las SIM se releen.
    androidx.lifecycle.compose.LifecycleResumeEffect(t) { t.refrescarSims(); onPauseOrDispose { } }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        val p = t.pendiente; t.pendiente = null
        if (p != null) {
            if (concedido) t.consultar(p.first, p.second)
            else {
                android.widget.Toast.makeText(contexto, "Sin permiso, te abro el marcador. Puedes darlo luego en Más → Alertas y permisos.",
                    android.widget.Toast.LENGTH_LONG).show()
                t.alMarcador(p.second)
            }
        }
    }
    t.pedirPermiso = { permiso.launch(Manifest.permission.CALL_PHONE) }
    CompositionLocalProvider(LocalTelefonia provides t) {
        contenido()
        t.pendiente?.let { (_, codigo) ->
            // Explicación antes de pedir el permiso «Teléfono» de Android.
            AlertDialog(onDismissRequest = { t.pendiente = null },
                title = { Text("Permiso para consultar") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Para preguntar a ETECSA y leer su respuesta, Android pide el permiso «Teléfono».")
                    Text("ARVIKO solo lo usa para las consultas que tú pulses. No hace llamadas ni compras por su cuenta.")
                } },
                confirmButton = { BotonPrincipal(onClick = { t.pedirPermiso() }) { Text("Dar permiso") } },
                dismissButton = { TextButton(onClick = { t.pendiente = null; t.alMarcador(codigo) }, modifier = Modifier.pulsable()) { Text("Marcar yo") } })
        }
    }
}

/** Las SIM para elegir; con dos ranuras y sin permiso, un botón para pedirlo. */
@Composable
fun ElegirSim(t: Telefonia, conTexto: Boolean = false) {
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { t.refrescarSims() }
    val contexto = androidx.compose.ui.platform.LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = org.arviko.connect.datos.SimsPersonales.version
    var editando by remember { mutableStateOf<org.arviko.connect.telefonia.Sim?>(null) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    val textoCabe = conTexto && maxWidth >= 400.dp
    // Con letra grande las dos SIM no caben en una fila: se desliza en vez de cortar el nombre.
    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        t.sims.forEach { s ->
            FilterChip(selected = s.subId == t.sim?.subId, onClick = { t.elegir(s) },
                label = { Text(org.arviko.connect.datos.SimsPersonales.etiqueta(contexto, s, t.sims.size > 1).removePrefix("SIM "), maxLines = 1) },
                leadingIcon = { PuntoSim(s) },
                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(selectedContainerColor = AZUL_BOTON,
                    selectedLabelColor = androidx.compose.ui.graphics.Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("sim-${s.ranura}").pulsable())
        }
        if (t.sims.size > 1 && textoCabe) TextButton(onClick = { editando = t.sim }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) {
            Text("Nombre y color", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1)
        } else if (t.sims.size > 1) androidx.compose.material3.IconButton(onClick = { editando = t.sim }, modifier = Modifier.size(48.dp).pulsable()) {
            androidx.compose.material3.Icon(org.arviko.connect.core.designsystem.Iconos.Ajustes, "Nombre y color",
                tint = androidx.compose.material3.MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
    }
    if (t.hayVariasRanuras && !t.puedeListarSims) {
        TextButton(onClick = { permiso.launch(Manifest.permission.READ_PHONE_STATE) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) {
            Text("Ver mis dos SIM")
        }
    }
    if (t.sims.size > 1) AvisoSimCambiada(t.sim)
    editando?.let { s -> DialogoNombreSim(s) { editando = null } }
}

/** La cola de «Actualizar todo» sigue tras un fallo suelto; se para si no tiene sentido seguir. */
internal fun seguirCola(r: RespuestaUssd): Boolean = when (r) {
    is RespuestaUssd.Correcta -> true
    RespuestaUssd.SinPermiso -> false
    is RespuestaUssd.Fallida -> r.motivo != org.arviko.connect.telefonia.SIN_COBERTURA &&
        r.salida != org.arviko.connect.telefonia.Salida.NINGUNA && r.salida != org.arviko.connect.telefonia.Salida.AJUSTES_RED
}
