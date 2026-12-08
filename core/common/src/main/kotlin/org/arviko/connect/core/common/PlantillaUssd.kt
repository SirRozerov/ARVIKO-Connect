package org.arviko.connect.core.common

/**
 * Rellena plantillas del catálogo como `*234*1*{numero}*{pin}*{importe}#`.
 *
 * Solo admite dígitos en los valores, para que nadie pueda inyectar `*` o `#`
 * y cambiar el significado del código USSD.
 */
object PlantillaUssd {
    private val MARCADOR = Regex("""\{([a-z_]+)\}""")

    fun marcadores(plantilla: String): Set<String> =
        MARCADOR.findAll(plantilla).map { it.groupValues[1] }.toSet()

    fun rellenar(plantilla: String, valores: Map<String, String>): String {
        val necesarios = marcadores(plantilla)
        val faltan = necesarios - valores.keys
        require(faltan.isEmpty()) { "Faltan valores: $faltan" }
        val sobran = valores.keys - necesarios
        require(sobran.isEmpty()) { "Valores que la plantilla no usa: $sobran" }
        valores.forEach { (clave, valor) ->
            // No se incluye el valor en el mensaje: podría ser un PIN.
            require(valor.isNotEmpty() && valor.all(Char::isDigit)) { "El valor de «$clave» debe tener solo dígitos" }
        }
        return MARCADOR.replace(plantilla) { valores.getValue(it.groupValues[1]) }
    }
}
