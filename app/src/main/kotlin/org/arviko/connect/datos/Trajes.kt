package org.arviko.connect.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.arviko.connect.core.designsystem.Traje

object Trajes {
    /** Sube al elegir o borrar: la interfaz vuelve a leer el traje. */
    var version by androidx.compose.runtime.mutableIntStateOf(0)
    private const val ARCHIVO = "apariencia"
    private const val CLAVE = "traje"

    fun logroDe(t: Traje): Logro? = when (t) {
        Traje.NORMAL -> null
        Traje.GORRA -> Logro.PRIMERA_CONSULTA
        Traje.ANTENA_ORO -> Logro.PRIMERA_RECARGA
        Traje.GAFAS -> Logro.PRIMERA_COMPRA
        Traje.PAJARITA -> Logro.PRIMERA_TRANSFERENCIA
        Traje.ANTENA_MENTA -> Logro.PRIMERA_NAUTA
        Traje.CORONA -> Logro.UNA_SEMANA
        Traje.GORRO_FIESTA -> Logro.MENSAJERO
        Traje.AURICULARES -> Logro.CURIOSO
        Traje.BUFANDA -> Logro.PRECAVIDO
        Traje.GORRO_NAVIDAD, Traje.CORAZON, Traje.FLOR, Traje.CORBATA -> null
    }

    fun desbloqueado(t: Traje, logros: Set<Logro>) = !t.deFecha && (logroDe(t)?.let { it in logros } ?: true)

    /** Si el logro se borró (Borrar todo), el traje vuelve al clásico. */
    fun elegido(c: Context): Traje {
        val t = runCatching { Traje.valueOf(c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString(CLAVE, null)!!) }.getOrDefault(Traje.NORMAL)
        return if (desbloqueado(t, Logros.conseguidos(c).keys)) t else Traje.NORMAL
    }

    /** El que se ve: el de la fecha especial si hoy toca, si no el elegido. */
    fun actual(c: Context): Traje = FechasEspeciales.deHoy(c) ?: elegido(c)

    fun elegir(c: Context, t: Traje): Boolean {
        if (!desbloqueado(t, Logros.conseguidos(c).keys)) return false
        c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().putString(CLAVE, t.name).apply()
        version++
        org.arviko.connect.widget.WidgetSaldo.actualizar(c)
        return true
    }
}
