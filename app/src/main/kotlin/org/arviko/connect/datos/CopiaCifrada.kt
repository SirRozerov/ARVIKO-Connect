package org.arviko.connect.datos

import android.content.Context
import kotlinx.coroutines.flow.first
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Copia cifrada con contraseña: lo mismo que la copia normal y además las contraseñas Nauta.
 * Formato: «ARVKC» · versión (1 byte) · iteraciones (4) · sal (16) · nonce (12) · AES-256-GCM.
 * La cabecera entera es AAD: cambiar un byte de ella hace fallar el descifrado.
 */
object CopiaCifrada {
    const val NOMBRE_ARCHIVO = "arviko-connect-copia.arvk"
    const val MIN_CONTRASENA = 8
    private val MAGIA = "ARVKC".toByteArray(Charsets.US_ASCII)
    private const val VERSION: Byte = 1
    const val ITERACIONES = 210_000
    // Tope: un archivo con un número enorme de iteraciones colgaría el teléfono.
    private const val MAX_ITERACIONES = 2_000_000
    private const val CABECERA = 5 + 1 + 4 + 16 + 12

    sealed class Error(mensaje: String) : Exception(mensaje) {
        class NoEsCopia : Error("Ese archivo no es una copia cifrada de ARVIKO Connect.")
        class VersionNueva : Error("Esta copia es de una versión más nueva de ARVIKO. Actualiza la app.")
        class ContrasenaMala : Error("La contraseña no es correcta, o el archivo está dañado.")
    }

    private fun clave(contrasena: CharArray, sal: ByteArray, iteraciones: Int): SecretKeySpec {
        val spec = PBEKeySpec(contrasena, sal, iteraciones, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }

    fun cifrar(texto: ByteArray, contrasena: CharArray, iteraciones: Int = ITERACIONES, azar: SecureRandom = SecureRandom()): ByteArray {
        require(iteraciones in 10_000..MAX_ITERACIONES) { "Iteraciones fuera de rango" }
        val sal = ByteArray(16).also(azar::nextBytes)
        val nonce = ByteArray(12).also(azar::nextBytes)
        val cabecera = ByteBuffer.allocate(CABECERA).put(MAGIA).put(VERSION).putInt(iteraciones).put(sal).put(nonce).array()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, clave(contrasena, sal, iteraciones), GCMParameterSpec(128, nonce))
        c.updateAAD(cabecera)
        return cabecera + c.doFinal(texto)
    }

    fun descifrar(archivo: ByteArray, contrasena: CharArray): ByteArray {
        if (archivo.size < CABECERA + 16 || !archivo.copyOfRange(0, 5).contentEquals(MAGIA)) throw Error.NoEsCopia()
        val b = ByteBuffer.wrap(archivo)
        b.position(5)
        if (b.get() != VERSION) throw Error.VersionNueva()
        val iteraciones = b.int
        if (iteraciones !in 10_000..MAX_ITERACIONES) throw Error.NoEsCopia()
        val sal = ByteArray(16).also { b.get(it) }
        val nonce = ByteArray(12).also { b.get(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, clave(contrasena, sal, iteraciones), GCMParameterSpec(128, nonce))
        c.updateAAD(archivo, 0, CABECERA)
        return try { c.doFinal(archivo, CABECERA, archivo.size - CABECERA) } catch (_: AEADBadTagException) { throw Error.ContrasenaMala() }
    }

    fun esCifrada(inicio: ByteArray) = inicio.size >= 5 && inicio.copyOfRange(0, 5).contentEquals(MAGIA)

    /** La copia normal más las contraseñas Nauta que se puedan leer. */
    suspend fun reunir(c: Context): Copia {
        val copia = CopiaSeguridad.reunir(c)
        val repo = RepositorioNauta.de(c)
        val conClave = BaseConnect.de(c).cuentas().todas().first().map { cuenta ->
            val clave = runCatching { repo.contrasena(cuenta.id) }.getOrNull()
            CuentaSinClave(cuenta.usuario, cuenta.alias, cuenta.tipo, clave?.let { String(it).also { _ -> it.fill('\u0000') } })
        }
        return copia.copy(cuentas = conClave)
    }

    suspend fun guardar(c: Context, contrasena: CharArray): ByteArray =
        cifrar(CopiaSeguridad.aJson(reunir(c), conClaves = true).toByteArray(Charsets.UTF_8), contrasena)

    suspend fun recuperar(c: Context, archivo: ByteArray, contrasena: CharArray): String {
        val texto = descifrar(archivo, contrasena).toString(Charsets.UTF_8)
        return CopiaSeguridad.restaurar(c, CopiaSeguridad.deJson(texto))
    }
}
