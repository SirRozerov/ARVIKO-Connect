package org.arviko.connect.core.parser

import org.arviko.connect.core.model.Cantidad
import org.arviko.connect.core.model.Confianza
import org.arviko.connect.core.model.Moneda
import org.arviko.connect.core.model.ResultadoParseo
import org.arviko.connect.core.model.Saldo
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.model.TipoSaldo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Parser tolerante de respuestas USSD de ETECSA.
 *
 * ESTADO: PROVISIONAL. Aún no tenemos textos reales (prueba de campo F2), así que
 * reconoce patrones genéricos (importes, datos, minutos, SMS, fechas) y marca el
 * resultado con [Confianza.PROVISIONAL]. Regla de oro: si no está seguro, devuelve
 * [ResultadoParseo.NoInterpretado] y la app enseña el texto original.
 */
object ParserUssd {
    const val VERSION = 1

    private const val NUM = """(\d+(?:[.,]\d+)?)"""
    private val DINERO = Regex("""$NUM\s*(CUP|USD)\b""", RegexOption.IGNORE_CASE)
    private val DATOS = Regex("""$NUM\s*(GB|MB|KB)\b""", RegexOption.IGNORE_CASE)
    private val HMS = Regex("""\b(\d{1,4}):([0-5]\d):([0-5]\d)\b""")
    private val MINUTOS = Regex("""$NUM\s*min(?:utos?)?\b""", RegexOption.IGNORE_CASE)
    private val SMS = Regex("""(\d+)\s*SMS\b""", RegexOption.IGNORE_CASE)
    /** Separa «… MB no activos. Datos: 1.91 GB …» sin partir decimales con punto («1.91»). */
    private val TRAMO = Regex("""(?<!\d)\.(?!\d)|;|\n""")
    private val SIN_DATOS_UTILES = Regex("""todus|no\s+activ""", RegexOption.IGNORE_CASE)
    private val SECUNDARIO = Regex("""todus|nacional|bono|diaria|no\s+activ""", RegexOption.IGNORE_CASE)
    private val DIAS = Regex("""v[aá]lid[oa]s?\s+(?:por\s+)?(\d{1,3})\s+d[ií]as?""", RegexOption.IGNORE_CASE)
    private val SMS_DETRAS = Regex("""\bSMS\s*:\s*(\d+)\b(?!\s*SMS)""", RegexOption.IGNORE_CASE)
    private val FECHA = Regex("""\b(\d{1,2})[-/](\d{1,2})[-/](\d{2}|\d{4})\b""")

/** Nunca lanza: una respuesta rara (cifras enormes, fechas imposibles) queda sin interpretar. */
    fun parsear(tipo: TipoConsulta, respuesta: String, hoy: LocalDate = LocalDate.now()): ResultadoParseo = try { parsearSinProteger(tipo, respuesta, hoy) } catch (e: RuntimeException) { ResultadoParseo.NoInterpretado(respuesta) }

    private fun parsearSinProteger(tipo: TipoConsulta, respuesta: String, hoy: LocalDate = LocalDate.now()): ResultadoParseo {
        if (respuesta.isBlank()) return ResultadoParseo.NoInterpretado(respuesta)
        val vence = primeraFecha(respuesta, hoy)
        val saldos = buildList {
            DINERO.findAll(respuesta).forEach { m ->
                val moneda = Moneda.valueOf(m.groupValues[2].uppercase())
                add(Saldo(tipoDinero(tipo), Cantidad.Dinero(aCentimos(m.groupValues[1]), moneda), vence))
            }
            // Por tramos («Tarifa: … . toDus: 1024.00 MB no activos. Datos: 1.91 GB validos 23 dias.»):
            // primero los datos de uso general; toDus, nacionales o «no activos» van detrás.
            // toDus y lo «no activo» no son datos que la persona pueda gastar: contarlos mostraba «1 GB» sin tener datos.
            val tramos = TRAMO.split(respuesta).filter { it.isNotBlank() && !SIN_DATOS_UTILES.containsMatchIn(it) }
            tramos.flatMap { t ->
                val secundario = SECUNDARIO.containsMatchIn(t)
                val venceTramo = DIAS.find(t)?.let { hoy.plusDays(it.groupValues[1].toLong()) } ?: vence
                DATOS.findAll(t).map { m -> Triple(secundario, m, venceTramo) }.toList()
            }.sortedBy { it.first }.forEach { (_, m, v) ->
                add(Saldo(TipoSaldo.DATOS, Cantidad.Datos(aBytes(m.groupValues[1], m.groupValues[2])), v))
            }
            val tiempos = HMS.findAll(respuesta).map { m ->
                val (h, mi, s) = m.destructured
                h.toLong() * 3600 + mi.toLong() * 60 + s.toLong()
            }.toList().ifEmpty {
                MINUTOS.findAll(respuesta).map { aDecimal(it.groupValues[1]).multiply(60.toBigDecimal()).toLong() }.toList()
            }
            tiempos.forEach { add(Saldo(TipoSaldo.VOZ, Cantidad.Tiempo(it), vence)) }
            SMS.findAll(respuesta).forEach { m ->
                add(Saldo(TipoSaldo.SMS, Cantidad.Mensajes(m.groupValues[1].toInt()), vence))
            }
            // *222#: «SMS: 1875» (el número va detrás).
            SMS_DETRAS.findAll(respuesta).forEach { m ->
                add(Saldo(TipoSaldo.SMS, Cantidad.Mensajes(m.groupValues[1].toInt()), vence))
            }
        }
        return if (saldos.isEmpty()) {
            ResultadoParseo.NoInterpretado(respuesta)
        } else {
            ResultadoParseo.Interpretado(respuesta, saldos, Confianza.PROVISIONAL, VERSION)
        }
    }

    private fun tipoDinero(tipo: TipoConsulta) = when (tipo) {
        TipoConsulta.SALDO -> TipoSaldo.PRINCIPAL
        TipoConsulta.BONO -> TipoSaldo.BONO
        TipoConsulta.AMIGOS -> TipoSaldo.AMIGOS
        else -> TipoSaldo.DESCONOCIDO
    }

    private fun aDecimal(texto: String) = texto.replace(',', '.').toBigDecimal()

    private fun aCentimos(texto: String): Long =
        aDecimal(texto).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()

    private fun aBytes(texto: String, unidad: String): Long {
        val factor = when (unidad.uppercase()) {
            "GB" -> 1024L * 1024 * 1024
            "MB" -> 1024L * 1024
            else -> 1024L
        }
        return aDecimal(texto).multiply(factor.toBigDecimal()).toLong()
    }

    private fun primeraFecha(texto: String, hoy: LocalDate): LocalDate? {
        val m = FECHA.find(texto) ?: return null
        val (d, mes, a) = m.destructured
        val anio = if (a.length == 2) 2000 + a.toInt() else a.toInt()
        return try {
            LocalDate.parse("%04d-%02d-%02d".format(anio, mes.toInt(), d.toInt()), DateTimeFormatter.ISO_LOCAL_DATE)
                .takeIf { it.year in (hoy.year - 1)..(hoy.year + 5) }
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
