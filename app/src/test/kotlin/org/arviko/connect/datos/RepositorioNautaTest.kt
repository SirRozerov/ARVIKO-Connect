package org.arviko.connect.datos

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositorioNautaTest {
    private val base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java)
        .allowMainThreadQueries().build()
    private val clave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val repo = RepositorioNauta(base.cuentas(), CifradorAesGcm { clave })
    private val secreto = "MiClaveSecreta-987"

    @After fun cerrar() = base.close()

    @Test fun laContrasenaNoQuedaEnClaroEnLaBase() = runBlocking {
        val id = repo.guardar(null, "pepe@nauta.com.cu", "Casa", TipoCuenta.WIFI, secreto.toCharArray())
        // Todo lo que hay en la tabla, leído tal cual (texto y bytes de cada columna).
        val todo = StringBuilder()
        base.query("SELECT * FROM cuentas_nauta", emptyArray()).use { c ->
            while (c.moveToNext()) for (i in 0 until c.columnCount) {
                if (c.getType(i) == android.database.Cursor.FIELD_TYPE_BLOB) todo.append(String(c.getBlob(i), Charsets.ISO_8859_1))
                else todo.append(c.getString(i))
            }
        }
        assertFalse("la contraseña aparece en claro", secreto in todo.toString())
        assertFalse(secreto in base.cuentas().una(id).toString())
        assertArrayEquals(secreto.toCharArray(), repo.contrasena(id))
    }

    @Test fun editarSinContrasenaConservaLaAnteriorYVaciaLaQuita() = runBlocking {
        val id = repo.guardar(null, "pepe@nauta.com.cu", "Casa", TipoCuenta.WIFI, secreto.toCharArray())
        repo.guardar(id, "pepe@nauta.com.cu", "Trabajo", TipoCuenta.HOGAR, null)
        assertEquals("Trabajo", repo.cuentas.first().single().alias)
        assertArrayEquals(secreto.toCharArray(), repo.contrasena(id))
        repo.guardar(id, "pepe@nauta.com.cu", "Trabajo", TipoCuenta.HOGAR, CharArray(0))
        assertNull(repo.contrasena(id))
    }

    @Test fun laContrasenaSeBorraDeMemoriaTrasGuardar() = runBlocking {
        val texto = secreto.toCharArray()
        repo.guardar(null, "pepe@nauta.com.cu", "", TipoCuenta.WIFI, texto)
        assertTrue(texto.all { it == '\u0000' })
        assertEquals("pepe@nauta.com.cu", repo.cuentas.first().single().alias)
    }

    @Test fun borrar() = runBlocking {
        val id = repo.guardar(null, "pepe@nauta.co.cu", "Casa", TipoCuenta.WIFI, null)
        repo.borrar(id)
        assertTrue(repo.cuentas.first().isEmpty())
    }

    @Test fun hogar() = runBlocking {
        repo.guardarHogar("hogar-30", 15)
        assertEquals(MiNautaHogar(1, "hogar-30", 15), repo.hogar.first())
    }
}
