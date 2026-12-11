package org.arviko.connect.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Ajustes pequeños de uso diario. Todos empiezan con el valor de antes de existir (nada cambia al actualizar). */
object Preferencias {
    const val ARCHIVO = "preferencias"
    var version by mutableIntStateOf(0); private set

    private fun p(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
    private fun poner(c: Context, clave: String, v: Boolean) {
        p(c).edit().putBoolean(clave, v).apply(); version++
    }

    fun ocultarMontos(c: Context) = p(c).getBoolean("ocultar_montos", false)
    fun ponerOcultarMontos(c: Context, v: Boolean) {
        poner(c, "ocultar_montos", v)
        org.arviko.connect.widget.WidgetSaldo.actualizar(c)
    }

    fun vibrar(c: Context) = p(c).getBoolean("vibrar", true)
    fun ponerVibrar(c: Context, v: Boolean) = poner(c, "vibrar", v)

    fun contadorEnBarra(c: Context) = p(c).getBoolean("contador_barra", false)
    fun ponerContadorEnBarra(c: Context, v: Boolean) { poner(c, "contador_barra", v); ContadorSesion.renotificar(c) }

    fun borrar(c: Context) { p(c).edit().clear().commit(); version++ }
}

const val MONTO_OCULTO = "••••"
