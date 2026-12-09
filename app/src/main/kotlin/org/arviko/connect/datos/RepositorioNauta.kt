package org.arviko.connect.datos

import android.content.Context
import java.util.UUID

/** Validación del usuario Nauta: solo cuentas @nauta.com.cu (internacional) o @nauta.co.cu (nacional). */
object UsuarioNauta {
    private val FORMA = Regex("""^[a-z0-9._-]+@nauta\.(com|co)\.cu$""")

    fun normalizar(texto: String) = texto.trim().lowercase()
    fun valido(texto: String) = FORMA.matches(normalizar(texto))
    fun nacional(texto: String) = normalizar(texto).endsWith("@nauta.co.cu")
}

/** Cuentas Nauta: guarda, cambia y borra; cifra la contraseña antes de tocar la base de datos. */
class RepositorioNauta(private val dao: CuentasDao, private val cifrador: CifradorAesGcm) {
    val cuentas = dao.todas()
    val hogar = dao.hogar()

    /**
     * Guarda la cuenta. [contrasena] null deja la que hubiera; vacía la quita. Se borra de memoria al terminar.
     * Devuelve el id.
     */
    suspend fun guardar(id: String?, usuario: String, alias: String, tipo: TipoCuenta, contrasena: CharArray?): String {
        require(UsuarioNauta.valido(usuario)) { "Usuario Nauta no válido" }
        val clave = id ?: UUID.randomUUID().toString()
        val anterior = dao.una(clave)
        try {
            val sellado = when {
                contrasena == null -> anterior?.let { a -> a.contrasenaIv?.let { Sellado(it, a.contrasenaCifrada!!) } }
                contrasena.isEmpty() -> null
                else -> cifrador.cifrar(contrasena, clave)
            }
            dao.guardar(CuentaNauta(clave, UsuarioNauta.normalizar(usuario), alias.trim().ifEmpty { UsuarioNauta.normalizar(usuario) },
                tipo, sellado?.iv, sellado?.datos))
        } finally {
            contrasena?.fill('\u0000')
        }
        return clave
    }

    /** La contraseña en claro, para pegarla en el portal. Quien la pide debe borrarla después (fill). */
    suspend fun contrasena(id: String): CharArray? {
        val c = dao.una(id) ?: return null
        val iv = c.contrasenaIv ?: return null
        return cifrador.descifrar(Sellado(iv, c.contrasenaCifrada ?: return null), id)
    }

    suspend fun borrar(id: String) = dao.borrar(id)

    suspend fun guardarHogar(planId: String?, diaPago: Int?) {
        require(diaPago == null || diaPago in 1..31)
        dao.guardarHogar(MiNautaHogar(planId = planId, diaPago = diaPago))
    }

    companion object {
        @Volatile private var unico: RepositorioNauta? = null
        fun de(contexto: Context): RepositorioNauta = unico ?: synchronized(this) {
            unico ?: RepositorioNauta(BaseConnect.de(contexto).cuentas(), CifradorAesGcm(ClaveKeystore::obtener)).also { unico = it }
        }
    }
}
