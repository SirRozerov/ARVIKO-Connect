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

    fun taparAlSalir(c: Context) = p(c).getBoolean("tapar_al_salir", false)
    fun ponerTaparAlSalir(c: Context, v: Boolean) = poner(c, "tapar_al_salir", v)
    fun alSalirDeLaApp(c: Context) {
        if (taparAlSalir(c) && !ocultarMontos(c)) ponerOcultarMontos(c, true)
    }

    fun vibrar(c: Context) = p(c).getBoolean("vibrar", true)
    fun ponerVibrar(c: Context, v: Boolean) = poner(c, "vibrar", v)

    fun contadorEnBarra(c: Context) = p(c).getBoolean("contador_barra", false)
    fun ponerContadorEnBarra(c: Context, v: Boolean) { poner(c, "contador_barra", v); ContadorSesion.renotificar(c) }

    fun modoSencillo(c: Context) = p(c).getBoolean("modo_sencillo", false)
    fun ponerModoSencillo(c: Context, v: Boolean) = poner(c, "modo_sencillo", v)

    /** Mes (AAAA-MM) cuyo resumen ya se cerró, para no volver a enseñarlo. */
    fun resumenVisto(c: Context): String? = p(c).getString("resumen_visto", null)
    fun ponerResumenVisto(c: Context, mes: String) { p(c).edit().putString("resumen_visto", mes).apply(); version++ }

    val LIMITES_VERIFICAR = listOf(0L, 100L, 250L, 500L, 1000L)
    /** CUP a partir de los que se pide huella o el bloqueo del teléfono (0 = nunca). */
    fun limiteVerificar(c: Context) = p(c).getLong("limite_verificar", 0L).takeIf { it in LIMITES_VERIFICAR } ?: 0L
    fun ponerLimiteVerificar(c: Context, cup: Long) { p(c).edit().putLong("limite_verificar", cup).apply(); version++ }
    fun pideVerificar(c: Context, centimos: Long) = limiteVerificar(c).let { it > 0 && centimos >= it * 100 }

    fun borrar(c: Context) { p(c).edit().clear().commit(); version++ }
}

const val MONTO_OCULTO = "••••"
