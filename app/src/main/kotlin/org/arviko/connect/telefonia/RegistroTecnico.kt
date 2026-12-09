package org.arviko.connect.telefonia

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Registro técnico de lo que la app manda a la red (código, método, SIM), para averiguar fallos
 * como «Opción no válida». Sin datos personales: números, PIN, montos y códigos de recarga van tapados.
 * Se guarda solo en el teléfono (últimas [MAX] líneas) y la persona puede copiarlo o borrarlo en Ajustes.
 */
object RegistroTecnico {
    const val MAX = 60
    private const val ARCHIVO = "registro-tecnico.txt"
    private val HORA = DateTimeFormatter.ofPattern("dd-MM HH:mm:ss")
    @Volatile private var dir: File? = null

    /** Última petición USSD (por sendUssdRequest): cuándo terminó y si ETECSA contestó. */
    @Volatile var ultimaUssdFin = 0L; private set
    @Volatile var ultimaUssdSinRespuesta = false; private set

    fun iniciar(c: Context) { dir = c.filesDir }

    fun anotar(accion: String, detalle: String) {
        val linea = "${LocalDateTime.now().format(HORA)} | $accion | $detalle | Android ${android.os.Build.VERSION.SDK_INT}"
        val f = dir?.let { File(it, ARCHIVO) } ?: return
        runCatching {
            synchronized(this) {
                val previas = if (f.exists()) f.readLines() else emptyList()
                f.writeText((previas + linea).takeLast(MAX).joinToString("\n", postfix = "\n"))
            }
        }
    }

    fun ussdTerminada(contesto: Boolean) {
        ultimaUssdFin = android.os.SystemClock.elapsedRealtime()
        ultimaUssdSinRespuesta = !contesto
    }

    /** Segundos desde la última petición USSD, o null si no hubo ninguna desde que se abrió la app. */
    fun haceUssd(): Long? = ultimaUssdFin.takeIf { it > 0 }?.let { (android.os.SystemClock.elapsedRealtime() - it) / 1000 }

    fun lineas(): List<String> = runCatching { dir?.let { File(it, ARCHIVO) }?.takeIf { it.exists() }?.readLines() }.getOrNull().orEmpty()

    fun borrar() { runCatching { dir?.let { File(it, ARCHIVO).delete() } } }

    /** Solo pruebas: olvidar la última USSD (estado del proceso). */
    internal fun olvidarUssd() { ultimaUssdFin = 0L; ultimaUssdSinRespuesta = false }

    /** Tapa lo personal: en transferencias, cambio de clave y recargas solo queda la forma del código. */
    fun tapar(codigo: String): String = when {
        codigo.startsWith("*234*") || codigo.startsWith("*662*") ->
            codigo.split('*').mapIndexed { i, p -> if (i <= 2 && p.length <= 3) p else p.replace(Regex("\\d"), "•") }.joinToString("*")
        codigo.startsWith("*99") && codigo.length > 3 -> "*99" + "•".repeat(codigo.length - 3)
        codigo.startsWith("#31#") && codigo.length > 4 -> "#31#" + "•".repeat(codigo.length - 4)
        else -> codigo
    }
}
