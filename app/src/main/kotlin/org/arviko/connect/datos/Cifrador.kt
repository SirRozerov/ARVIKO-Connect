package org.arviko.connect.datos

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Texto cifrado con su vector de inicio (IV). Ninguno de los dos es secreto por sí solo. */
class Sellado(val iv: ByteArray, val datos: ByteArray)

/**
 * Cifra las contraseñas de Nauta con AES-256-GCM.
 *
 * - IV aleatorio de 12 bytes en cada cifrado (lo genera el propio cifrador).
 * - AAD = id de la cuenta: un cifrado copiado a otra cuenta no se puede descifrar.
 * - Se trabaja con CharArray para poder borrar la contraseña de memoria después.
 *
 * La clave la da [clave]: en el teléfono, el almacén de claves de Android (no exportable);
 * en las pruebas, una clave en memoria.
 */
class CifradorAesGcm(private val clave: () -> SecretKey) {
    fun cifrar(texto: CharArray, aad: String): Sellado {
        val bytes = Charsets.UTF_8.encode(java.nio.CharBuffer.wrap(texto)).let { b -> ByteArray(b.remaining()).also { b.get(it) } }
        try {
            val c = Cipher.getInstance(TRANSFORMACION)
            c.init(Cipher.ENCRYPT_MODE, clave())
            c.updateAAD(aad.toByteArray(Charsets.UTF_8))
            return Sellado(c.iv, c.doFinal(bytes))
        } finally {
            bytes.fill(0)
        }
    }

    fun descifrar(s: Sellado, aad: String): CharArray {
        val c = Cipher.getInstance(TRANSFORMACION)
        c.init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(128, s.iv))
        c.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val bytes = c.doFinal(s.datos)
        try {
            val chars = Charsets.UTF_8.decode(java.nio.ByteBuffer.wrap(bytes))
            return CharArray(chars.remaining()).also { chars.get(it) }
        } finally {
            bytes.fill(0)
        }
    }

    companion object {
        const val TRANSFORMACION = "AES/GCM/NoPadding"
    }
}

/** Clave AES-256 del almacén de claves de Android: se crea la primera vez y nunca sale del teléfono. */
object ClaveKeystore {
    private const val ALIAS = "connect_nauta_v1"

    @Synchronized
    fun obtener(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return gen.generateKey()
    }
}
