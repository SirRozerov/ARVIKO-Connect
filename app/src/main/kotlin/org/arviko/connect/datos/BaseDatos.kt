package org.arviko.connect.datos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

enum class TipoCuenta { WIFI, HOGAR }

/** Cuenta Nauta. La contraseña solo se guarda cifrada (AES-256-GCM, AAD = id). */
@Entity(tableName = "cuentas_nauta")
data class CuentaNauta(
    @PrimaryKey val id: String,
    val usuario: String,
    val alias: String,
    val tipo: TipoCuenta,
    val contrasenaIv: ByteArray?,
    val contrasenaCifrada: ByteArray?,
) {
    // Sin la contraseña en equals/hashCode/toString: así nunca acaba en un log por descuido.
    override fun equals(other: Any?) = other is CuentaNauta && other.id == id && other.usuario == usuario &&
        other.alias == alias && other.tipo == tipo
    override fun hashCode() = id.hashCode()
    override fun toString() = "CuentaNauta(id=$id, alias=$alias, tipo=$tipo)"
    val tieneContrasena get() = contrasenaCifrada != null
}

/** «Mi Nauta Hogar»: datos que escribe la persona (no se consultan a ETECSA). */
@Entity(tableName = "nauta_hogar")
data class MiNautaHogar(
    @PrimaryKey val id: Int = 1,
    val planId: String?,
    val diaPago: Int?,
)

/** Respuesta de ETECSA a una consulta USSD, tal cual llegó (histórico con su fecha). */
@Entity(tableName = "consultas", indices = [androidx.room.Index("subId", "tipo", "fechaMs")])
data class ConsultaGuardada(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subId: Int,
    val tipo: String,
    val codigo: String,
    val respuesta: String,
    val fechaMs: Long,
)

/** Recarga nacional apuntada a mano (fecha y importe), para estimar cuándo se puede volver a recargar. */
@Entity(tableName = "recargas")
data class RecargaApuntada(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subId: Int,
    val diaEpoca: Long,
    val importeCup: Long,
)

@Dao
interface ConsultasDao {
    @androidx.room.Insert suspend fun guardar(c: ConsultaGuardada): Long

    /** La última respuesta de cada tipo de consulta de esa SIM. */
    @Query("SELECT * FROM consultas WHERE subId = :subId AND id IN (SELECT MAX(id) FROM consultas WHERE subId = :subId GROUP BY tipo)")
    fun ultimas(subId: Int): Flow<List<ConsultaGuardada>>

    /** La última respuesta guardada de un tipo (antes de la consulta nueva, para comparar). */
    /** Respuestas «Error Temporal» que versiones anteriores guardaron como dato. */
    @Query("DELETE FROM consultas WHERE LENGTH(respuesta) < 120 AND (LOWER(respuesta) LIKE '%error temporal%' OR LOWER(respuesta) LIKE '%intente mas tarde%')")
    suspend fun borrarErrores(): Int

    @Query("SELECT * FROM consultas WHERE subId = :subId AND tipo = :tipo ORDER BY id DESC LIMIT 1")
    suspend fun ultima(subId: Int, tipo: String): ConsultaGuardada?

    @Query("SELECT * FROM consultas WHERE subId = :subId ORDER BY fechaMs DESC LIMIT :n")
    fun historial(subId: Int, n: Int = 50): Flow<List<ConsultaGuardada>>

    @androidx.room.Insert suspend fun anotar(r: RecargaApuntada): Long

    @Query("SELECT * FROM recargas WHERE subId = :subId ORDER BY diaEpoca")
    fun recargas(subId: Int): Flow<List<RecargaApuntada>>

    @Query("SELECT * FROM recargas")
    suspend fun todasRecargas(): List<RecargaApuntada>

    @Query("DELETE FROM recargas WHERE id = :id")
    suspend fun borrarRecarga(id: Long)
}

@Dao
interface CuentasDao {
    @Query("SELECT * FROM cuentas_nauta ORDER BY alias COLLATE NOCASE")
    fun todas(): Flow<List<CuentaNauta>>

    @Query("SELECT * FROM cuentas_nauta WHERE id = :id")
    suspend fun una(id: String): CuentaNauta?

    @Upsert suspend fun guardar(c: CuentaNauta)

    @Query("DELETE FROM cuentas_nauta WHERE id = :id")
    suspend fun borrar(id: String)

    @Query("SELECT * FROM nauta_hogar WHERE id = 1")
    fun hogar(): Flow<MiNautaHogar?>

    @Upsert suspend fun guardarHogar(h: MiNautaHogar)
}

/** Destinatario frecuente de transferencias: lo guarda la persona al transferir (alias opcional). */
@Entity(tableName = "destinatarios")
data class Destinatario(
    @PrimaryKey val numero: String,
    val alias: String,
    val usos: Int = 1,
    val ultimoMs: Long,
)

@Dao
interface DestinatariosDao {
    @Query("SELECT * FROM destinatarios ORDER BY usos DESC, ultimoMs DESC LIMIT 12")
    fun frecuentes(): Flow<List<Destinatario>>

    @Query("SELECT * FROM destinatarios WHERE numero = :numero")
    suspend fun uno(numero: String): Destinatario?

    @Upsert suspend fun guardar(d: Destinatario)

    @Query("SELECT * FROM destinatarios")
    suspend fun todos(): List<Destinatario>

    @Query("DELETE FROM destinatarios WHERE numero = :numero")
    suspend fun borrar(numero: String)
}

/** Compra lanzada desde ARVIKO (para el registro de gastos). Se apunta al enviarla: ETECSA confirma en su menú. */
@Entity(tableName = "compras")
data class CompraApuntada(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subId: Int,
    val productoId: String,
    val nombre: String,
    val centimos: Long,
    val fechaMs: Long,
)

@Dao
interface ComprasDao {
    @Insert suspend fun apuntar(c: CompraApuntada): Long

    @Query("SELECT * FROM compras WHERE subId = :subId ORDER BY fechaMs DESC")
    fun todas(subId: Int): Flow<List<CompraApuntada>>

    @Query("SELECT * FROM compras")
    suspend fun lista(): List<CompraApuntada>
}

class Conversores {
    @TypeConverter fun deTipo(t: TipoCuenta) = t.name
    @TypeConverter fun aTipo(s: String) = TipoCuenta.valueOf(s)
}

@Database(
    entities = [CuentaNauta::class, MiNautaHogar::class, ConsultaGuardada::class, RecargaApuntada::class, Destinatario::class, CompraApuntada::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [androidx.room.AutoMigration(from = 1, to = 2), androidx.room.AutoMigration(from = 2, to = 3), androidx.room.AutoMigration(from = 3, to = 4)],
)
@TypeConverters(Conversores::class)
abstract class BaseConnect : RoomDatabase() {
    abstract fun cuentas(): CuentasDao
    abstract fun consultas(): ConsultasDao
    abstract fun destinatarios(): DestinatariosDao
    abstract fun compras(): ComprasDao

    companion object {
        @Volatile private var unica: BaseConnect? = null

        fun de(contexto: Context): BaseConnect = unica ?: synchronized(this) {
            unica ?: Room.databaseBuilder(contexto.applicationContext, BaseConnect::class.java, "connect.db").build().also { unica = it }
        }
    }
}
