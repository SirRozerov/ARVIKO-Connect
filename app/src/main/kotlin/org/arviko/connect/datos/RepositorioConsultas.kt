package org.arviko.connect.datos

import android.content.Context
import kotlinx.coroutines.flow.Flow
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.telefonia.MotorUssd
import org.arviko.connect.telefonia.RespuestaUssd

/** Consultas USSD: las manda por la SIM elegida y guarda cada respuesta con su hora. */
class RepositorioConsultas(
    private val dao: ConsultasDao,
    private val enviar: suspend (subId: Int, codigo: String) -> RespuestaUssd,
    private val reloj: () -> Long = System::currentTimeMillis,
    private val comprasDao: ComprasDao? = null,
    /** Igual que [enviar] pero SIN reintento: una transferencia nunca se repite sola. */
    private val enviarSinReintento: suspend (subId: Int, codigo: String) -> RespuestaUssd = enviar,
) {
    /** Envía el código de transferencia (lleva el PIN): no se guarda en ningún sitio. */
    suspend fun transferir(subId: Int, codigo: String): RespuestaUssd = enviarSinReintento(subId, codigo)

    fun ultimas(subId: Int): Flow<List<ConsultaGuardada>> = dao.ultimas(subId)
    fun historial(subId: Int, n: Int = 200): Flow<List<ConsultaGuardada>> = dao.historial(subId, n)
    fun compras(subId: Int): Flow<List<CompraApuntada>> = comprasDao?.todas(subId) ?: kotlinx.coroutines.flow.flowOf(emptyList())
    suspend fun apuntarCompra(c: CompraApuntada) { comprasDao?.apuntar(c) }
    fun recargas(subId: Int): Flow<List<RecargaApuntada>> = dao.recargas(subId)

    suspend fun consultar(subId: Int, tipo: TipoConsulta, codigo: String): RespuestaUssd {
        val r = enviar(subId, codigo)
        if (r is RespuestaUssd.Correcta) dao.guardar(ConsultaGuardada(subId = subId, tipo = tipo.name, codigo = codigo, respuesta = r.texto, fechaMs = reloj()))
        return r
    }

    suspend fun limpiarErrores() = dao.borrarErrores()

    suspend fun ultima(subId: Int, tipo: TipoConsulta): ConsultaGuardada? = dao.ultima(subId, tipo.name)

    suspend fun anotarRecarga(subId: Int, dia: java.time.LocalDate, importeCup: Long) {
        require(importeCup > 0)
        dao.anotar(RecargaApuntada(subId = subId, diaEpoca = dia.toEpochDay(), importeCup = importeCup))
    }

    suspend fun borrarRecarga(id: Long) = dao.borrarRecarga(id)

    companion object {
        @Volatile private var unico: RepositorioConsultas? = null
        fun de(c: Context): RepositorioConsultas = unico ?: synchronized(this) {
            unico ?: MotorUssd(c.applicationContext).let { m ->
                RepositorioConsultas(BaseConnect.de(c).consultas(), { s, cod -> m.enviar(s.takeIf { it >= 0 }, cod) },
                    comprasDao = BaseConnect.de(c).compras(),
                    enviarSinReintento = { s, cod -> m.enviar(s.takeIf { it >= 0 }, cod, reintentar = false) })
            }.also { unico = it }
        }

        /** Solo para pruebas: un repositorio con USSD simulado. */
        internal fun ponerParaPruebas(r: RepositorioConsultas?) { unico = r }
    }
}

/** «hace 5 min», «hace 3 h», «hace 2 días». */
fun antiguedad(desdeMs: Long, ahoraMs: Long): String {
    val min = ((ahoraMs - desdeMs) / 60_000).coerceAtLeast(0)
    return when {
        min < 1 -> "ahora mismo"
        min < 60 -> "hace $min min"
        min < 60 * 24 -> "hace ${min / 60} h"
        min < 60 * 48 -> "hace 1 día"
        else -> "hace ${min / (60 * 24)} días"
    }
}
