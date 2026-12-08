package org.arviko.connect.core.common

/**
 * Normaliza números móviles cubanos a 8 dígitos.
 *
 * Supuesto [H]: los móviles de Cubacel tienen 8 dígitos y empiezan por 5 o 6.
 * Se confirmará con la prueba de campo F4.
 */
object NumeroCubacel {
    private val PREFIJOS_INTERNACIONALES = listOf("+53", "0053")

    fun normalizar(entrada: String): String? {
        var limpio = entrada.filterNot { it.isWhitespace() || it == '-' || it == '(' || it == ')' || it == '.' }
        PREFIJOS_INTERNACIONALES.firstOrNull { limpio.startsWith(it) }?.let { limpio = limpio.removePrefix(it) }
        if (limpio.length == 10 && limpio.startsWith("53")) limpio = limpio.removePrefix("53")
        return limpio.takeIf { it.length == 8 && it.all(Char::isDigit) && (it[0] == '5' || it[0] == '6') }
    }

    /** «5*****23»: para mostrar o guardar en textos crudos sin exponer el número completo. */
    fun enmascarar(numero: String): String =
        if (numero.length <= 3) "*".repeat(numero.length)
        else numero.first() + "*".repeat(numero.length - 3) + numero.takeLast(2)
}
