package org.arviko.connect.datos

import android.content.Context
import java.util.UUID

/**
 * Usuario Nauta. Hay varios tipos: @nauta.com.cu (Nauta), @nauta.co.cu (nacional) y Nauta Plus
 * (…@nautaplus…). Se acepta cualquier usuario con forma de correo: si no es de un tipo conocido,
 * la pantalla solo avisa «revisa el usuario» (ETECSA puede tener tipos nuevos).
 */
object UsuarioNauta {
    private val FORMA = Regex("""^[a-z0-9._+-]+@[a-z0-9-]+(\.[a-z0-9-]+)*$""")

    fun normalizar(texto: String) = texto.trim().lowercase()
    fun valido(texto: String) = FORMA.matches(normalizar(texto))
    fun nacional(texto: String) = normalizar(texto).endsWith("@nauta.co.cu")

    /** «Nauta», «Nauta nacional», «Nauta Plus» o null si el dominio no es uno conocido. */
    fun tipo(texto: String): String? {
        val u = normalizar(texto)
        return when {
            !valido(u) -> null
            u.endsWith("@nauta.com.cu") -> "Nauta"
            u.endsWith("@nauta.co.cu") -> "Nauta nacional"
            "@nautaplus" in u -> "Nauta Plus"
            else -> null
        }
    }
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

    /**
     * La contraseña en claro, para pegarla en el portal. Quien la pide debe borrarla después (fill).
     * Si no se puede descifrar (clave de Android perdida, p. ej. tras restaurar el teléfono) lanza
     * [ContrasenaIlegible]: la cuenta NUNCA se borra sola; la persona vuelve a escribir la contraseña.
     */
    suspend fun contrasena(id: String): CharArray? {
        val c = dao.una(id) ?: return null
        val iv = c.contrasenaIv ?: return null
        val datos = c.contrasenaCifrada ?: return null
        return try { cifrador.descifrar(Sellado(iv, datos), id) } catch (e: java.security.GeneralSecurityException) {
            throw ContrasenaIlegible()
        } catch (e: IllegalArgumentException) { throw ContrasenaIlegible() }
    }

    suspend fun borrar(id: String) = dao.borrar(id)
    suspend fun una(id: String) = dao.una(id)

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

/** La contraseña guardada no se pudo leer. La cuenta se conserva; hay que escribir la contraseña otra vez. */
class ContrasenaIlegible : Exception("No se pudo leer la contraseña guardada")
