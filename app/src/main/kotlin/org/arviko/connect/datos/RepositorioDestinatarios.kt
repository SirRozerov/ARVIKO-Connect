package org.arviko.connect.datos

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** Agenda de destinatarios frecuentes: solo en este teléfono, solo los que la persona decide guardar. */
class RepositorioDestinatarios(private val dao: DestinatariosDao, private val reloj: () -> Long = System::currentTimeMillis) {
    fun frecuentes(): Flow<List<Destinatario>> = dao.frecuentes()

    /** Suma un uso; el alias nuevo manda si no está vacío, si no se queda el que había. */
    suspend fun anotar(numero: String, alias: String) {
        require(numero.length == 8 && numero.all(Char::isDigit))
        val antes = dao.uno(numero)
        dao.guardar(Destinatario(numero, alias.trim().take(30).ifBlank { antes?.alias.orEmpty() }, (antes?.usos ?: 0) + 1, reloj()))
    }

    suspend fun borrar(numero: String) = dao.borrar(numero)

    companion object {
        @Volatile private var unico: RepositorioDestinatarios? = null
        fun de(c: Context): RepositorioDestinatarios = unico ?: synchronized(this) {
            unico ?: RepositorioDestinatarios(BaseConnect.de(c).destinatarios()).also { unico = it }
        }

        /** Solo para pruebas. */
        internal fun ponerParaPruebas(r: RepositorioDestinatarios?) { unico = r }
    }
}
