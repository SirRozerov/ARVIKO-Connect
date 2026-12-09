package org.arviko.connect.telefonia

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

data class Sim(val subId: Int, val ranura: Int, val nombre: String)

/**
 * SIM del teléfono. Con una sola ranura se usa la SIM por defecto, sin pedir permisos. Con dos,
 * para saber cuáles hay hace falta el permiso «Teléfono» (READ_PHONE_STATE): se pide solo entonces.
 * La SIM elegida se recuerda por su subscriptionId.
 */
object Sims {
    private fun prefs(c: Context) = c.getSharedPreferences("sims", Context.MODE_PRIVATE)

    fun ranuras(c: Context): Int {
        val tm = c.getSystemService(TelephonyManager::class.java) ?: return 0
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 30) tm.activeModemCount else tm.phoneCount
    }

    fun puedeListar(c: Context) = c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission")
    fun lista(c: Context): List<Sim> {
        if (puedeListar(c)) {
            val sm = c.getSystemService(SubscriptionManager::class.java)
            val activas = try { sm?.activeSubscriptionInfoList.orEmpty() } catch (_: SecurityException) { emptyList() }
            if (activas.isNotEmpty()) return activas.sortedBy { it.simSlotIndex }
                .map { Sim(it.subscriptionId, it.simSlotIndex + 1, it.displayName?.toString().orEmpty().ifBlank { "SIM ${it.simSlotIndex + 1}" }) }
        }
        val defecto = SubscriptionManager.getDefaultVoiceSubscriptionId().takeIf { it != SubscriptionManager.INVALID_SUBSCRIPTION_ID }
            ?: SubscriptionManager.getDefaultSubscriptionId()
        return listOf(Sim(defecto, 1, "SIM"))
    }

    fun elegida(c: Context, lista: List<Sim>): Sim? {
        val guardada = prefs(c).getInt("sub_id", Int.MIN_VALUE)
        return lista.firstOrNull { it.subId == guardada } ?: lista.firstOrNull()
    }

    fun elegir(c: Context, s: Sim) = prefs(c).edit().putInt("sub_id", s.subId).apply()
}
