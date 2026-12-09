package org.arviko.connect.datos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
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

class Conversores {
    @TypeConverter fun deTipo(t: TipoCuenta) = t.name
    @TypeConverter fun aTipo(s: String) = TipoCuenta.valueOf(s)
}

@Database(entities = [CuentaNauta::class, MiNautaHogar::class], version = 1, exportSchema = true)
@TypeConverters(Conversores::class)
abstract class BaseConnect : RoomDatabase() {
    abstract fun cuentas(): CuentasDao

    companion object {
        @Volatile private var unica: BaseConnect? = null

        fun de(contexto: Context): BaseConnect = unica ?: synchronized(this) {
            unica ?: Room.databaseBuilder(contexto.applicationContext, BaseConnect::class.java, "connect.db").build().also { unica = it }
        }
    }
}
