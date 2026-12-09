package org.arviko.connect.datos

import android.content.Context
import kotlinx.coroutines.flow.Flow
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.telefonia.MotorUssd
import org.arviko.connect.telefonia.RespuestaUssd

/** Consultas USSD: las manda por la SIM elegida y guarda cada respuesta con su hora. */
class RepositorioConsultas(private val dao: ConsultasDao, private val motor: MotorUssd?, private val reloj: () -> Long = System::currentTimeMillis) {
    fun ultimas(subId: Int): Flow<List<ConsultaGuardada>> = dao.ultimas(subId)
    fun recargas(subId: Int): Flow<List<RecargaApuntada>> = dao.recargas(subId)

    suspend fun consultar(subId: Int, tipo: TipoConsulta, codigo: String): RespuestaUssd {
        val r = motor?.enviar(subId, codigo) ?: RespuestaUssd.Fallida("Sin línea móvil")
        if (r is RespuestaUssd.Correcta) dao.guardar(ConsultaGuardada(subId = subId, tipo = tipo.name, codigo = codigo, respuesta = r.texto, fechaMs = reloj()))
        return r
    }

    suspend fun anotarRecarga(subId: Int, dia: java.time.LocalDate, importeCup: Long) {
        require(importeCup > 0)
        dao.anotar(RecargaApuntada(subId = subId, diaEpoca = dia.toEpochDay(), importeCup = importeCup))
    }

    suspend fun borrarRecarga(id: Long) = dao.borrarRecarga(id)

    companion object {
        @Volatile private var unico: RepositorioConsultas? = null
        fun de(c: Context): RepositorioConsultas = unico ?: synchronized(this) {
            unico ?: RepositorioConsultas(BaseConnect.de(c).consultas(), MotorUssd(c.applicationContext)).also { unico = it }
        }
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
