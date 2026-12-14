package org.arviko.connect.ui

import android.content.Context
import org.arviko.connect.core.designsystem.EstadoMascota

/** Una cara de ARVIKO: la escena y el fotograma que mejor la cuenta. */
data class Expresion(val estado: EstadoMascota, val fotograma: Int)

/** Roz (11 dic 2026): en las imágenes que se comparten ARVIKO no repite la misma cara dos veces seguidas. */
object Expresiones {
    val PEDIR = listOf(
        Expresion(EstadoMascota.GUINO, 2), Expresion(EstadoMascota.ALEGRE, 0), Expresion(EstadoMascota.SORPRENDIDO, 2),
        Expresion(EstadoMascota.TRISTE, 0), Expresion(EstadoMascota.CELEBRA, 3), Expresion(EstadoMascota.VACIO, 4),
    )
    val ALEGRIA = listOf(
        Expresion(EstadoMascota.CELEBRA, 0), Expresion(EstadoMascota.CELEBRA, 3), Expresion(EstadoMascota.ALEGRE, 2),
        Expresion(EstadoMascota.SORPRENDIDO, 1), Expresion(EstadoMascota.GUINO, 2), Expresion(EstadoMascota.EXITO, 2),
    )

    private fun prefs(c: Context) = c.getSharedPreferences("expresiones", Context.MODE_PRIVATE)

    fun elegir(lista: List<Expresion>, anterior: Expresion?, azar: kotlin.random.Random = kotlin.random.Random.Default): Expresion =
        lista.filter { it != anterior }.ifEmpty { lista }.random(azar)

    /** Elige una cara distinta de la última que salió en esa [lista] y la recuerda. */
    fun siguiente(c: Context, clave: String, lista: List<Expresion>): Expresion {
        val p = prefs(c)
        val anterior = p.getString(clave, null)?.split(':')?.let { (e, f) ->
            runCatching { Expresion(EstadoMascota.valueOf(e), f.toInt()) }.getOrNull()
        }
        return elegir(lista, anterior).also { p.edit().putString(clave, "${it.estado.name}:${it.fotograma}").apply() }
    }
}
