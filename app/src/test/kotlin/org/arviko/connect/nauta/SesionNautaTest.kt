package org.arviko.connect.nauta

import android.content.Context
import org.arviko.connect.datos.CifradorAesGcm
import org.arviko.connect.datos.CuentaNauta
import org.arviko.connect.datos.TipoCuenta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SesionNautaTest {
    private val clave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val c: Context = RuntimeEnvironment.getApplication()

    @Test fun losDatosDeCierreSeGuardanCifradosYSeLeenTrasReiniciar() {
        SesionNauta.cifrador = CifradorAesGcm { clave }
        val d = DatosSesion(PortalNauta.CIERRE, "get", listOf("ATTRIBUTE_UUID" to "UUIDSECRETO99", "CSRFHW" to "x", "username" to "u@nauta.com.cu"))
        SesionNauta.guardar(c, CUENTA, d)
        val enDisco = c.getSharedPreferences("sesion_nauta_directa", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse("UUIDSECRETO99" in enDisco)
        // Proceso nuevo: nada en memoria, solo el disco y la misma llave.
        SesionNauta.cifrador = CifradorAesGcm { clave }
        assertEquals(d, SesionNauta.leer(c))
        assertEquals(CUENTA.id, SesionNauta.cuenta(c))
        SesionNauta.borrar(c)
        assertNull(SesionNauta.leer(c))
    }

    private companion object {
        val CUENTA = CuentaNauta(id = "c1", usuario = "u@nauta.com.cu", alias = "Casa", tipo = TipoCuenta.WIFI, contrasenaIv = null, contrasenaCifrada = null)
    }
}
