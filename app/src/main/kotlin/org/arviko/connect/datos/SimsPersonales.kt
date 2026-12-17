package org.arviko.connect.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.arviko.connect.telefonia.Sim

data class SimPersonal(val nombre: String, val color: Int)

/**
 * Nombre y color que la persona pone a cada SIM. Se guardan por subId (solo en este teléfono).
 * Android cambia el subId si se saca y se vuelve a meter la SIM o se cambia de línea: por eso también
 * se apunta qué subId tenía cada ranura, para ofrecer volver a elegir.
 */
object SimsPersonales {
    const val ARCHIVO = "sims_personales"
    const val MAX_NOMBRE = 16
    val COLORES = listOf(0xFF22D3EE, 0xFF3B82F6, 0xFF22C55E, 0xFFF59E0B, 0xFFEC4899, 0xFFA3A3A3)
    var version by mutableIntStateOf(0); private set

    private fun p(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun de(c: Context, subId: Int): SimPersonal? {
        val nombre = p(c).getString("nombre_$subId", null)?.takeIf { it.isNotBlank() } ?: return null
        return SimPersonal(nombre, p(c).getInt("color_$subId", 0).coerceIn(COLORES.indices))
    }

    fun poner(c: Context, sim: Sim, nombre: String, color: Int) {
        val limpio = nombre.trim().take(MAX_NOMBRE)
        p(c).edit().apply {
            if (limpio.isEmpty()) { remove("nombre_${sim.subId}"); remove("color_${sim.subId}") }
            else { putString("nombre_${sim.subId}", limpio); putInt("color_${sim.subId}", color.coerceIn(COLORES.indices)) }
            putInt("ranura_${sim.ranura}", sim.subId)
            remove("antes_${sim.ranura}")
        }.apply()
        version++
    }

    /** La SIM de esa ranura ya no es la que tenía nombre: devuelve el nombre de antes para ofrecerlo. */
    fun cambiada(c: Context, sim: Sim): SimPersonal? {
        val antes = p(c).getInt("ranura_${sim.ranura}", Int.MIN_VALUE)
        if (antes == Int.MIN_VALUE || antes == sim.subId || de(c, sim.subId) != null) return null
        if (p(c).getBoolean("descartado_${sim.ranura}_${sim.subId}", false)) return null
        return de(c, antes)
    }

    fun descartarCambio(c: Context, sim: Sim) {
        p(c).edit().putBoolean("descartado_${sim.ranura}_${sim.subId}", true).apply(); version++
    }

    fun etiqueta(c: Context, sim: Sim, varias: Boolean): String =
        de(c, sim.subId)?.nombre ?: if (varias) "SIM ${sim.ranura} · ${sim.nombre}" else sim.nombre

    /** Para frases: «con «Trabajo» (SIM 1)» o «con la SIM 1». */
    fun conCual(c: Context, sim: Sim?): String {
        val ranura = sim?.ranura ?: 1
        val propio = sim?.let { de(c, it.subId) } ?: return "la SIM $ranura"
        return "«${propio.nombre}» (SIM $ranura)"
    }
}
