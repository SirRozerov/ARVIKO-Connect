package org.arviko.connect.ui

import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.ResultadoParseo
import org.arviko.connect.datos.ConsultaGuardada
import org.arviko.connect.core.model.Saldo
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.model.TipoSaldo
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.core.parser.EstimadorRecarga
import org.arviko.connect.core.parser.ParserRecarga
import org.arviko.connect.core.parser.ParserUssd
import org.arviko.connect.core.parser.Recarga
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Textos que ARVIKO enseña a partir de una respuesta de ETECSA. Funciones puras: se prueban sin
 * teléfono. Si no se entiende la respuesta, no se inventa nada: se dice que llegó y se enseña tal cual.
 */

private val ES = Locale.forLanguageTag("es")
internal val FECHA_LARGA: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES)

// Meses escritos a mano: según la versión de Android, el «MMM» en español sale con punto («dic.») o sin él.
private val MESES_CORTOS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
    .withIndex().associate { (i, m) -> (i + 1).toLong() to m }
internal val FECHA_CORTA: DateTimeFormatter = java.time.format.DateTimeFormatterBuilder()
    .appendValue(java.time.temporal.ChronoField.DAY_OF_MONTH).appendLiteral(' ')
    .appendText(java.time.temporal.ChronoField.MONTH_OF_YEAR, MESES_CORTOS).appendLiteral(' ')
    .appendValue(java.time.temporal.ChronoField.YEAR, 4).toFormatter(ES)

/**
 * Qué enseñar sobre la próxima recarga. Manda la respuesta de ETECSA (*222*732#); sin ella, el
 * cálculo con las recargas apuntadas (estimado). Null = no hay nada todavía.
 */
internal fun estadoRecarga(respuesta: String?, recargas: List<Recarga>, hoy: LocalDate): EstadoRecarga? = when {
    respuesta != null -> ParserRecarga.parsear(respuesta, hoy)
    recargas.isNotEmpty() -> EstimadorRecarga.estimar(recargas, hoy)
    else -> null
}

/** Una sola forma en toda la app: «Puedes recargar desde el 28 dic» + «Faltan 19 días», o «Ya puedes recargar». */
internal fun textosRecarga(estado: EstadoRecarga, hoy: LocalDate): Pair<String, String?> = when (estado) {
    is EstadoRecarga.Bloqueada -> {
        val n = estado.diasQueFaltan(hoy)
        "Puedes recargar desde el ${FECHA_CORTA.format(estado.desde)}" to
            (if (n == 1L) "Falta 1 día" else "Faltan $n días")
    }
    is EstadoRecarga.Disponible -> "Ya puedes recargar" to estado.restanteCup?.let { "Hasta $it CUP más este mes" }
    is EstadoRecarga.SinInterpretar -> estado.respuestaCruda to null
}

/** Texto corto de una cantidad: «245,50 CUP», «1,5 GB», «12 min», «20 SMS». */
internal fun Cantidad.texto(): String = when (this) {
    is Cantidad.Dinero -> "${cantidadTexto(centimos / 100.0)} $moneda"
    is Cantidad.Datos -> if (bytes >= 1L shl 30) {
        "%.2f".format(Locale.ROOT, bytes / (1L shl 30).toDouble()).trimEnd('0').trimEnd('.').replace('.', ',') + " GB"
    } else "${bytes / (1L shl 20)} MB"
    is Cantidad.Tiempo -> if (segundos >= 3600) "${segundos / 3600} h ${segundos % 3600 / 60} min" else "${segundos / 60} min"
    is Cantidad.Mensajes -> "$cantidad SMS"
}

/** Lo que ARVIKO entiende de una respuesta (lista vacía si nada). */
/**
 * [fechaMs]: cuándo respondió ETECSA. «Válidos 23 días» cuenta desde ESE día, no desde hoy: si no, al
 * releer una respuesta guardada la fecha de vencimiento se correría un día cada día (mejora 3).
 */
internal fun saldosDe(tipo: TipoConsulta, respuesta: String?, fechaMs: Long? = null): List<Saldo> =
    respuesta?.let {
        val dia = fechaMs?.let { ms -> java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
            ?: java.time.LocalDate.now()
        (ParserUssd.parsear(tipo, it, dia) as? ResultadoParseo.Interpretado)?.saldos
    }.orEmpty()

/** El valor principal de una consulta (el saldo principal en *222#, lo primero en las demás). */
internal fun principalDe(tipo: TipoConsulta, respuesta: String?, fechaMs: Long? = null): Saldo? {
    val s = saldosDe(tipo, respuesta, fechaMs)
    return if (tipo == TipoConsulta.SALDO) s.firstOrNull { it.tipo == TipoSaldo.PRINCIPAL } ?: s.firstOrNull() else s.firstOrNull()
}

/**
 * Datos, minutos y SMS de Inicio: salen de *222# (una consulta lo trae todo, como lo ve la persona
 * al marcarlo). Si la consulta detallada (*222*328#…) es más reciente, manda esa, que trae la vigencia.
 */
internal fun recursoDe(tipo: TipoConsulta, saldo222: ConsultaGuardada?, detalle: ConsultaGuardada?): Pair<Saldo?, ConsultaGuardada?> {
    val tipoSaldo = when (tipo) {
        TipoConsulta.DATOS -> TipoSaldo.DATOS
        TipoConsulta.VOZ -> TipoSaldo.VOZ
        TipoConsulta.SMS -> TipoSaldo.SMS
        else -> return principalDe(tipo, detalle?.respuesta, detalle?.fechaMs) to detalle
    }
    val de222 = saldosDe(TipoConsulta.SALDO, saldo222?.respuesta).firstOrNull { it.tipo == tipoSaldo }?.copy(vence = null)
    val delDetalle = principalDe(tipo, detalle?.respuesta, detalle?.fechaMs)
    val de222Reciente = saldo222 != null && saldosDe(TipoConsulta.SALDO, saldo222.respuesta).isNotEmpty() && (detalle == null || saldo222.fechaMs >= detalle.fechaMs)
    return when {
        de222 == null && de222Reciente -> null to saldo222
        de222 != null && (detalle == null || delDetalle == null || saldo222!!.fechaMs >= detalle.fechaMs) -> de222 to saldo222
        delDetalle != null -> delDetalle to detalle
        else -> null to (detalle ?: saldo222?.takeIf { de222 != null })
    }
}

/** El aviso de arriba al llegar la respuesta: «Tu saldo es de 250,00 CUP». */
internal fun mensajeConsulta(tipo: TipoConsulta, respuesta: String, hoy: LocalDate = LocalDate.now()): String {
    if (tipo == TipoConsulta.PROXIMA_RECARGA) {
        val e = ParserRecarga.parsear(respuesta, hoy)
        if (e is EstadoRecarga.SinInterpretar) return "ETECSA respondió sobre tu recarga"
        // La fecha sale una sola vez, en la tarjeta de recarga de Inicio; el aviso solo confirma.
        return if (e is EstadoRecarga.Bloqueada) "ETECSA respondió: mira abajo cuándo puedes recargar" else textosRecarga(e, hoy).first
    }
    val v = principalDe(tipo, respuesta)?.cantidad?.texto() ?: return "ETECSA respondió a tu consulta"
    return when (tipo) {
        TipoConsulta.SALDO -> "Tu saldo es de $v"
        TipoConsulta.BONO -> "Tu bono es de $v"
        TipoConsulta.DATOS -> "Tienes $v de datos"
        TipoConsulta.VOZ -> "Te quedan $v de llamadas"
        TipoConsulta.SMS -> "Te quedan $v"
        TipoConsulta.AMIGOS -> "Plan Amigo: $v"
        else -> "ETECSA respondió: $v"
    }
}

/** Solo números Cubacel: «+53 5123 4567» → «51234567». Null si no lo parece. */
internal fun numeroCubacel(texto: String): String? {
    var d = texto.filter(Char::isDigit)
    if (d.length == 12 && d.startsWith("0053")) d = d.drop(4)
    if (d.length == 10 && d.startsWith("53")) d = d.drop(2)
    return d.takeIf { it.length == 8 && (it[0] == '5' || it[0] == '6') }
}

/** «51234523» → «5*****23», para el resumen. */
internal fun numeroOculto(n: String): String = if (n.length < 4) n else n.first() + "*".repeat(n.length - 3) + n.takeLast(2)

/** ¿El saldo nuevo es mayor que el anterior? (para celebrar una recarga). Sin uno de los dos, no. */
internal fun saldoSubio(antes: String?, ahora: String): Boolean {
    val a = (principalDe(TipoConsulta.SALDO, antes)?.cantidad as? Cantidad.Dinero)?.centimos ?: return false
    val b = (principalDe(TipoConsulta.SALDO, ahora)?.cantidad as? Cantidad.Dinero)?.centimos ?: return false
    return b > a
}


/** Cómo se siente ARVIKO con tu saldo: contento si estás por encima del umbral, preocupado si no. */
enum class Animo { SIN_DATOS, CONTENTO, PREOCUPADO }

internal fun animoSaldo(respuestaSaldo: String?, umbralCup: Long): Animo {
    val c = (principalDe(TipoConsulta.SALDO, respuestaSaldo)?.cantidad as? Cantidad.Dinero)?.centimos ?: return Animo.SIN_DATOS
    return if (c < umbralCup * 100) Animo.PREOCUPADO else Animo.CONTENTO
}

/** La cara de ARVIKO según el último saldo guardado (nunca se consulta para esto). */
internal fun caraSaldo(respuestaSaldo: String?): org.arviko.connect.core.designsystem.EstadoMascota {
    val c = (principalDe(TipoConsulta.SALDO, respuestaSaldo)?.cantidad as? Cantidad.Dinero)?.centimos
        ?: return org.arviko.connect.core.designsystem.EstadoMascota.DORMIDO
    return when {
        c < 100_00 -> org.arviko.connect.core.designsystem.EstadoMascota.TRISTE
        c <= 500_00 -> org.arviko.connect.core.designsystem.EstadoMascota.ALEGRE
        else -> org.arviko.connect.core.designsystem.EstadoMascota.SORPRENDIDO
    }
}

internal fun fraseAnimo(a: Animo, umbralCup: Long): String? = when (a) {
    Animo.SIN_DATOS -> null
    Animo.CONTENTO -> "¡Vas bien de saldo!"
    Animo.PREOCUPADO -> "Te queda poco saldo (menos de $umbralCup CUP)"
}
