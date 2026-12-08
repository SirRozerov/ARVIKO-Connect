package org.arviko.connect.ui

/**
 * Datos INVENTADOS para enseñar las pantallas. Ningún número, cuenta ni saldo es real.
 * Se quitarán cuando lleguen las consultas USSD de verdad.
 */
data class SimEjemplo(
    val ranura: Int,
    val nombre: String,
    val numeroOculto: String,
    val saldoCup: String,
    val bono: String?,
    val bonoVence: String?,
    val datos: String?,
    val datosVence: String?,
    val actualizado: String,
    val antigua: Boolean,
    val recargaRestanteCup: String,
    val recargaHasta: String,
)

data class SesionNautaEjemplo(val cuenta: String, val usado: String, val restante: String, val proporcionUsada: Float)

object DatosEjemplo {
    val sims = listOf(
        SimEjemplo(1, "Personal", "+53 5••• ••12", "245,50", "120,00 CUP", "20-12", "1,5 GB", "03-01", "hace 2 h", false, "180", "15-12"),
        SimEjemplo(2, "Trabajo", "+53 5••• ••87", "38,00", null, null, "300 MB", "11-12", "hace 3 días", true, "25", "10-12"),
    )

    val nauta = SesionNautaEjemplo(cuenta = "usuario.ejemplo@nauta.com.cu", usado = "0 h 42 min", restante = "9 h 18 min", proporcionUsada = 0.07f)
}
