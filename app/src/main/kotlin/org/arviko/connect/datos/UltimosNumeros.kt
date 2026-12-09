package org.arviko.connect.datos

import android.content.Context

/**
 * Últimos números usados para *99 (cobro revertido), #31# (número oculto) y transferencias.
 * Solo en este teléfono, como mucho 5 por tipo, se pueden borrar uno a uno y entran en «Borrar todo».
 * Nunca se guarda el PIN ni el monto: solo el número.
 */
object UltimosNumeros {
    enum class Tipo(val clave: String) { COBRO_REVERTIDO("99"), OCULTO("31"), TRANSFERENCIA("transferencia") }
    internal const val ARCHIVO = "ultimos_numeros"
    private const val MAX = 5
    private fun prefs(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun lista(c: Context, t: Tipo): List<String> =
        prefs(c).getString(t.clave, "").orEmpty().split(',').filter { it.length == 8 && it.all(Char::isDigit) }

    fun anotar(c: Context, t: Tipo, numero: String) {
        if (numero.length != 8 || !numero.all(Char::isDigit)) return
        val nueva = (listOf(numero) + lista(c, t).filter { it != numero }).take(MAX)
        prefs(c).edit().putString(t.clave, nueva.joinToString(",")).apply()
    }

    fun quitar(c: Context, t: Tipo, numero: String) {
        prefs(c).edit().putString(t.clave, lista(c, t).filter { it != numero }.joinToString(",")).apply()
    }
}
