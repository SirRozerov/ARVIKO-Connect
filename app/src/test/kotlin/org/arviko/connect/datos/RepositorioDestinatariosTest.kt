package org.arviko.connect.datos

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositorioDestinatariosTest {
    private val base = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BaseConnect::class.java).allowMainThreadQueries().build()
    private var ahora = 1000L
    private val repo = RepositorioDestinatarios(base.destinatarios()) { ahora }

    @Test fun cuentaUsosYGuardaElAlias() = runBlocking {
        repo.anotar("51234523", "Mamá")
        ahora = 2000; repo.anotar("51234523", "")
        ahora = 3000; repo.anotar("59876543", "Tienda")
        val l = repo.frecuentes().first()
        assertEquals(listOf("51234523", "59876543"), l.map { it.numero })
        assertEquals(Destinatario("51234523", "Mamá", 2, 2000), l[0])
        repo.borrar("51234523")
        assertEquals(listOf("59876543"), repo.frecuentes().first().map { it.numero })
    }

    @Test(expected = IllegalArgumentException::class)
    fun soloNumerosValidos(): Unit = runBlocking { repo.anotar("123", "x") }
}
