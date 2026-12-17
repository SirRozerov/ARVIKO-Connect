package org.arviko.connect.ui

import android.content.Intent
import android.net.NetworkCapabilities
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.arviko.connect.acerca.Enlaces
import org.arviko.connect.acerca.GITHUB_INCIDENCIAS
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.datos.BloqueInicio
import org.arviko.connect.datos.BloquesInicio
import org.arviko.connect.datos.NotificacionSaldo
import org.arviko.connect.datos.Preferencias
import org.arviko.connect.datos.RepositorioConsultas
import org.arviko.connect.datos.SimsPersonales
import org.arviko.connect.red.AvisoRedReceptor
import org.arviko.connect.red.AvisosRed
import org.arviko.connect.red.VelocidadServicio
import org.arviko.connect.telefonia.RespuestaUssd
import org.arviko.connect.telefonia.Sim
import org.arviko.connect.widget.DatosWidget
import org.arviko.connect.widget.WidgetSaldo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Version11Test {
    private val app get() = RuntimeEnvironment.getApplication()
    private val enviados = mutableListOf<String>()
    private lateinit var base: BaseConnect

    @Before fun preparar() {
        base = Room.inMemoryDatabaseBuilder(app, BaseConnect::class.java).allowMainThreadQueries().build()
        RepositorioConsultas.ponerParaPruebas(RepositorioConsultas(base.consultas(), { _, codigo ->
            enviados += codigo; RespuestaUssd.Correcta("Saldo: 8.96 CUP.")
        }, comprasDao = base.compras()))
    }

    @After fun limpiar() { RepositorioConsultas.ponerParaPruebas(null); base.close() }

    @Test fun lasFechasDeVencimientoLlevanElAno() {
        assertEquals("27 dic 2026", FECHA_CORTA.format(LocalDate.of(2026, 12, 27)))
        assertEquals("3 sep 2027", FECHA_CORTA.format(LocalDate.of(2027, 9, 3)))
        assertEquals("27 de diciembre de 2026", FECHA_LARGA.format(LocalDate.of(2026, 12, 27)))
    }

    @Test fun githubLlevaAlRepositorioPublico() {
        assertEquals("https://github.com/SirRozerov/ARVIKO-Connect", Enlaces.GITHUB)
        assertEquals("https://github.com/SirRozerov/ARVIKO-Connect/issues", GITHUB_INCIDENCIAS)
    }

    @Test fun volverATaparAlSalirSoloSiEstaActivo() {
        Preferencias.ponerOcultarMontos(app, false)
        Preferencias.alSalirDeLaApp(app)
        assertFalse(Preferencias.ocultarMontos(app))
        Preferencias.ponerTaparAlSalir(app, true)
        Preferencias.alSalirDeLaApp(app)
        assertTrue(Preferencias.ocultarMontos(app))
    }

    @Test fun simConNombreYColorYAvisoSiCambia() {
        val sim = Sim(11, 1, "Cubacel")
        assertEquals("SIM 1 · Cubacel", SimsPersonales.etiqueta(app, sim, varias = true))
        assertEquals("la SIM 1", SimsPersonales.conCual(app, sim))
        SimsPersonales.poner(app, sim, "  Trabajo  ", 2)
        assertEquals("Trabajo", SimsPersonales.etiqueta(app, sim, varias = true))
        assertEquals(2, SimsPersonales.de(app, 11)!!.color)
        assertEquals("«Trabajo» (SIM 1)", SimsPersonales.conCual(app, sim))
        val nueva = Sim(12, 1, "Cubacel")
        assertEquals("Trabajo", SimsPersonales.cambiada(app, nueva)!!.nombre)
        SimsPersonales.descartarCambio(app, nueva)
        assertNull(SimsPersonales.cambiada(app, nueva))
        SimsPersonales.poner(app, sim, "x".repeat(40), 99)
        assertEquals(SimsPersonales.MAX_NOMBRE, SimsPersonales.de(app, 11)!!.nombre.length)
        assertEquals(SimsPersonales.COLORES.lastIndex, SimsPersonales.de(app, 11)!!.color)
    }

    @Test fun bloquesDelInicioSeOrdenanYEsconden() {
        assertEquals(BloqueInicio.entries, BloquesInicio.ordenDe(null))
        assertEquals(BloqueInicio.NAUTA, BloquesInicio.ordenDe("NAUTA,RARO,NAUTA").first())
        assertEquals(BloqueInicio.entries.size, BloquesInicio.ordenDe("NAUTA,RARO").size)
        BloquesInicio.mover(app, BloqueInicio.PROXIMOS, -100)
        assertEquals(BloqueInicio.PROXIMOS, BloquesInicio.orden(app).first())
        BloquesInicio.mostrar(app, BloqueInicio.NAUTA, false)
        assertFalse(BloqueInicio.NAUTA in BloquesInicio.visibles(app))
        BloquesInicio.restablecer(app)
        assertEquals(BloqueInicio.entries, BloquesInicio.visibles(app))
    }

    @Test fun notificacionDeSaldoApagadaYRespetaOcultar() {
        assertFalse(NotificacionSaldo.activa(app))
        val d = WidgetSaldo.ocultarMontos(DatosWidget("250,00 CUP", "120,00 CUP", "", "", "Datos: 1,9 GB"))
        val k = NotificacionSaldo.contenido(d, 5L)
        assertFalse(k.titulo.contains("250"))
        assertEquals("Datos: 1,9 GB", k.texto)
    }

    @Test fun avisosDeRedApagadosYSinPeticionesPropias() {
        AvisosRed.Tipo.entries.forEach { assertFalse(AvisosRed.activo(app, it)) }
        assertTrue(AvisosRed.peticion(AvisosRed.Tipo.INTERNET).hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        assertTrue(AvisosRed.peticion(AvisosRed.Tipo.PORTAL).hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))
        assertTrue(AvisosRed.tocaAvisar(0L, 20 * 60_000L))
        assertFalse(AvisosRed.tocaAvisar(10 * 60_000L, 12 * 60_000L))
    }

    @Test fun velocidadApagadaYTextos() {
        assertFalse(VelocidadServicio.activa(app))
        assertEquals(0L, VelocidadServicio.porSegundo(-500, 2500))
        assertEquals(400_000L, VelocidadServicio.porSegundo(1_000_000, 2500))
        assertEquals("400 KB/s", VelocidadServicio.texto(400_000))
        assertEquals("1,5 MB/s", VelocidadServicio.texto(1_500_000))
        assertEquals("1,5" to "MB", VelocidadServicio.partesIcono(1_500_000))
        assertEquals("12" to "MB", VelocidadServicio.partesIcono(12_000_000))
    }

    @Test fun numerosUtilesSinGratisYConFuente() {
        (EMERGENCIAS + NUMEROS_ETECSA).forEach { assertTrue(it.fuente.startsWith("https://")) }
        assertTrue(NUMEROS_ETECSA.any { it.marcar == "114" })
        val fuente = File("src/main/kotlin/org/arviko/connect/ui/Servicios.kt").readText()
        assertFalse(fuente.contains("· gratis"))
    }

    @Test fun guiaDeInstalacionExplicaPlayProtectYHuella() {
        assertTrue(PASOS_INSTALACION.any { "Instalar de todas formas" in it.botones })
        assertTrue(PASOS_INSTALACION.any { "No desinstales" in it.texto })
        assertTrue(HUELLA_OFICIAL.startsWith("75:36:28:EA") && HUELLA_OFICIAL.endsWith("E6:C2:FF:A5"))
    }

    /** Regla fija de Roz: nada que corra en segundo plano puede lanzar un USSD ni una llamada. */
    @Test fun ningunComponenteDeFondoLlamaAlMotorUssd() {
        val manifiesto = File("src/main/AndroidManifest.xml").readText()
        val clases = Regex("""<(receiver|service)\s+android:name="\.([\w.]+)"""").findAll(manifiesto).map { it.groupValues[2] }.toList()
        assertTrue(clases.size >= 10)
        val prohibido = Regex("""MotorUssd|sendUssdRequest|placeCall|marcarCompra|marcarDirecto|abrirMarcador|RepositorioConsultas|consultarSeguidas|\.consultar\(|\.transferir\(""")
        val fuentes = File("src/main/kotlin").walk().filter { it.extension == "kt" }.toList()
        clases.forEach { clase ->
            val nombre = clase.substringAfterLast('.')
            val archivo = fuentes.firstOrNull { Regex("""class $nombre\b""").containsMatchIn(it.readText()) }
                ?: error("No encuentro la clase $clase")
            val trozo = prohibido.find(archivo.readText())
            assertNull("${archivo.name} (de $clase) usa «${trozo?.value}»", trozo)
        }
        listOf("datos/NotificacionSaldo.kt", "red/AvisosRed.kt", "red/VelocidadServicio.kt", "red/GastoDatos.kt", "nauta/ReconexionNauta.kt").forEach {
            assertNull(it, prohibido.find(File("src/main/kotlin/org/arviko/connect/$it").readText()))
        }
    }

    @Test fun avisosNuevosNoConsultanAEtecsa() = runBlocking {
        NotificacionSaldo.activar(app, true)
        AvisosRed.activar(app, AvisosRed.Tipo.INTERNET, true)
        AvisosRed.activar(app, AvisosRed.Tipo.PORTAL, true)
        NotificacionSaldo.pintar(app)
        AvisoRedReceptor().onReceive(app, Intent(AvisosRed.ACCION).putExtra("tipo", "PORTAL"))
        AvisoRedReceptor().onReceive(app, Intent(AvisosRed.ACCION).putExtra("tipo", "INTERNET"))
        AvisosRed.alRecibir(app, AvisosRed.Tipo.PORTAL, null, System.currentTimeMillis() + 60_000)
        AvisoRedReceptor().onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(300)
        assertEquals(emptyList<String>(), enviados)
        val nm = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        assertTrue(nm.allNotifications.any { it.extras.getString("android.title") == "¿Entrar a Nauta?" })
    }
}
