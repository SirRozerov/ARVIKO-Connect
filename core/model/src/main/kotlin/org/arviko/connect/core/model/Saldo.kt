package org.arviko.connect.core.model

import java.time.LocalDate

/** Monedas que usa ETECSA en sus ofertas. */
enum class Moneda { CUP, USD }

/** Qué tipo de saldo describe una línea de la respuesta de ETECSA. */
enum class TipoSaldo { PRINCIPAL, BONO, DATOS, DATOS_NACIONALES, VOZ, SMS, AMIGOS, DESCONOCIDO }

/** Consultas USSD que ofrece ARVIKO (ver RF-C1…C6). */
enum class TipoConsulta { SALDO, BONO, DATOS, VOZ, SMS, AMIGOS, VALIDACION, PROXIMA_RECARGA }

/** Cantidad normalizada, para no mezclar unidades. */
sealed interface Cantidad {
    /** Importe en céntimos para evitar errores de coma flotante. */
    data class Dinero(val centimos: Long, val moneda: Moneda) : Cantidad
    data class Datos(val bytes: Long) : Cantidad
    data class Tiempo(val segundos: Long) : Cantidad
    data class Mensajes(val cantidad: Int) : Cantidad
}

data class Saldo(
    val tipo: TipoSaldo,
    val cantidad: Cantidad,
    val vence: LocalDate? = null,
)

/** Grado de confianza del parser: PROVISIONAL hasta tener textos reales de ETECSA (prueba F2). */
enum class Confianza { VERIFICADA, PROVISIONAL }

sealed interface ResultadoParseo {
    val respuestaCruda: String

    data class Interpretado(
        override val respuestaCruda: String,
        val saldos: List<Saldo>,
        val confianza: Confianza,
        val parserVersion: Int,
    ) : ResultadoParseo

    /** No se inventa ningún valor: la UI muestra el texto original. */
    data class NoInterpretado(override val respuestaCruda: String) : ResultadoParseo
}
