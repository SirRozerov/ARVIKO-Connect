package org.arviko.connect.datos

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.crypto.KeyGenerator

/**
 * Al actualizar ARVIKO Connect no se pierde nada (Roz: en otras apps se borraban las cuentas Nauta).
 * Se crea la base tal como la dejaba cada versión anterior (esquemas guardados en app/schemas),
 * con datos dentro, y se abre con la versión actual: todo tiene que seguir ahí. Datos ficticios.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActualizacionDatosTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val esquemas = File("schemas/org.arviko.connect.datos.BaseConnect")

    /** La versión de @Database (la anotación no llega al ejecutable: se lee del código). */
    private fun versionActual() = Regex("""version = (\d+),""").find(File("src/main/kotlin/org/arviko/connect/datos/BaseDatos.kt").readText())!!
        .groupValues[1].toInt()

    /** Base vacía con el esquema exacto de la versión [v], como la dejó el APK de entonces. */
    private fun crearComoVersion(v: Int, archivo: File): SQLiteDatabase {
        archivo.delete()
        val bd = JSONObject(File(esquemas, "$v.json").readText()).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(archivo, null)
        val tablas = bd.getJSONArray("entities")
        for (i in 0 until tablas.length()) {
            val t = tablas.getJSONObject(i)
            db.execSQL(t.getString("createSql").replace("\${TABLE_NAME}", t.getString("tableName")))
            t.optJSONArray("indices")?.let { ix -> for (j in 0 until ix.length()) {
                val x = ix.getJSONObject(j); db.execSQL(x.getString("createSql").replace("\${TABLE_NAME}", t.getString("tableName")))
            } }
        }
        val setup = bd.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.version = v
        return db
    }

    @Test fun hayEsquemaGuardadoParaCadaVersion() {
        (1..versionActual()).forEach { assertTrue("falta el esquema $it", File(esquemas, "$it.json").exists()) }
        // Nunca borrar la base al cambiar de versión.
        val codigo = File("src/main/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse(codigo.contains("fallbackToDestructiveMigration"))
    }

    @Test fun desdeCadaVersionAnteriorNoSePierdeNada() = runBlocking {
        val clave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cifrador = CifradorAesGcm { clave }
        for (v in 1 until versionActual()) {
            val archivo = app.getDatabasePath("prueba-v$v.db").apply { parentFile?.mkdirs() }
            val sellado = cifrador.cifrar("ClaveDePrueba-$v".toCharArray(), "c$v")
            crearComoVersion(v, archivo).apply {
                execSQL("INSERT INTO cuentas_nauta (id, usuario, alias, tipo, contrasenaIv, contrasenaCifrada) VALUES (?,?,?,?,?,?)",
                    arrayOf("c$v", "prueba$v@nauta.com.cu", "Casa $v", "WIFI", sellado.iv, sellado.datos))
                execSQL("INSERT INTO nauta_hogar (id, planId, diaPago) VALUES (1, 'hogar-1', 15)")
                if (v >= 2) {
                    execSQL("INSERT INTO consultas (subId, tipo, codigo, respuesta, fechaMs) VALUES (1, 'SALDO', '*222#', 'Saldo: 120.50 CUP', 1)")
                    execSQL("INSERT INTO recargas (subId, diaEpoca, importeCup) VALUES (1, 20000, 500)")
                }
                if (v >= 3) execSQL("INSERT INTO destinatarios (numero, alias, usos, ultimoMs) VALUES ('51234567', 'Mamá', 3, 1)")
                close()
            }
            // La versión actual abre esa base (migraciones automáticas de Room).
            val base = Room.databaseBuilder(app, BaseConnect::class.java, archivo.absolutePath).allowMainThreadQueries().build()
            val repo = RepositorioNauta(base.cuentas(), cifrador)
            val cuenta = base.cuentas().todas().first().single()
            assertEquals("prueba$v@nauta.com.cu", cuenta.usuario)
            assertEquals("Casa $v", cuenta.alias)
            assertArrayEquals("ClaveDePrueba-$v".toCharArray(), repo.contrasena("c$v"))
            assertEquals(15, base.cuentas().hogar().first()?.diaPago)
            if (v >= 2) {
                assertEquals("Saldo: 120.50 CUP", base.consultas().ultima(1, "SALDO")?.respuesta)
                assertEquals(1, base.consultas().todasRecargas().size)
            }
            if (v >= 3) assertEquals("Mamá", base.destinatarios().todos().single().alias)
            base.close()
        }
    }

    @Test fun lasCuentasSiguenTrasCerrarYAbrirLaApp() = runBlocking {
        val clave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val archivo = app.getDatabasePath("reinicio.db").apply { parentFile?.mkdirs(); delete() }
        fun abrir() = Room.databaseBuilder(app, BaseConnect::class.java, archivo.absolutePath).allowMainThreadQueries().build()
        val b1 = abrir()
        val id = RepositorioNauta(b1.cuentas(), CifradorAesGcm { clave }).guardar(null, "casa.prueba@nauta.com.cu", "Casa", TipoCuenta.HOGAR, "Secreta-1".toCharArray())
        b1.close()
        val b2 = abrir()
        assertArrayEquals("Secreta-1".toCharArray(), RepositorioNauta(b2.cuentas(), CifradorAesGcm { clave }).contrasena(id))
        b2.close()
    }

    @Test fun siNoSePuedeDescifrarSeAvisaYNoSeBorraNada() = runBlocking {
        val base = Room.inMemoryDatabaseBuilder(app, BaseConnect::class.java).allowMainThreadQueries().build()
        val vieja = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val id = RepositorioNauta(base.cuentas(), CifradorAesGcm { vieja }).guardar(null, "prueba@nauta.com.cu", "Móvil", TipoCuenta.WIFI, "Secreta-2".toCharArray())
        RepositorioNauta(base.cuentas(), CifradorAesGcm { vieja }).guardar(null, "otra@nauta.com.cu", "Otra", TipoCuenta.WIFI, null)
        // Otra clave (como si Android la hubiera perdido): aviso claro, y las cuentas siguen.
        val nueva = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val repo = RepositorioNauta(base.cuentas(), CifradorAesGcm { nueva })
        assertThrows(ContrasenaIlegible::class.java) { runBlocking { repo.contrasena(id) } }
        assertEquals(2, base.cuentas().todas().first().size)
        assertNotNull(base.cuentas().una(id)?.contrasenaCifrada)
        base.close()
    }
}
