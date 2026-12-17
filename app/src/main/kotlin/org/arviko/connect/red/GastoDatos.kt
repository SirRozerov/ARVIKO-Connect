package org.arviko.connect.red

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.time.LocalDate
import java.time.ZoneId

data class GastoApp(val nombre: String, val bytes: Long)

data class GastoDia(val dia: LocalDate, val movilBytes: Long, val wifiBytes: Long)

/**
 * Gasto de datos por día con los contadores de Android (NetworkStatsManager). Necesita el «acceso de
 * uso», que la persona da a mano en Ajustes del teléfono. Solo se lee al abrir la pantalla: nada en
 * segundo plano, nada sale del teléfono.
 */
object GastoDatos {
    const val OTRAS = "Otras"

    fun tieneAcceso(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val modo = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
            else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        return modo == AppOpsManager.MODE_ALLOWED
    }

    fun pedirAcceso(c: Context) {
        val conPaquete = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { c.startActivity(conPaquete) }.isFailure)
            org.arviko.connect.telefonia.abrirSeguro(c, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                "Abre Ajustes → Apps → Acceso especial → Acceso a datos de uso.")
    }

    fun ultimosDias(c: Context, dias: Int = 7, hoy: LocalDate = LocalDate.now(), zona: ZoneId = ZoneId.systemDefault()): List<GastoDia> {
        val nsm = c.getSystemService(NetworkStatsManager::class.java) ?: return emptyList()
        return (dias - 1 downTo 0).map { atras ->
            val dia = hoy.minusDays(atras.toLong())
            val desde = dia.atStartOfDay(zona).toInstant().toEpochMilli()
            val hasta = dia.plusDays(1).atStartOfDay(zona).toInstant().toEpochMilli()
            GastoDia(dia, total(nsm, ConnectivityManager.TYPE_MOBILE, desde, hasta), total(nsm, ConnectivityManager.TYPE_WIFI, desde, hasta))
        }
    }

    /**
     * Datos móviles de hoy por app, de más a menos. Los nombres salen solo de los UID que aparecen en las
     * cuentas de Android; las apps que no tienen icono en el menú no se ven sin un permiso mayor y se suman como «Otras».
     */
    fun porAppHoy(c: Context, max: Int = 6, hoy: LocalDate = LocalDate.now(), zona: ZoneId = ZoneId.systemDefault()): List<GastoApp> {
        val nsm = c.getSystemService(NetworkStatsManager::class.java) ?: return emptyList()
        val desde = hoy.atStartOfDay(zona).toInstant().toEpochMilli()
        val porUid = HashMap<Int, Long>()
        runCatching {
            @Suppress("DEPRECATION")
            val s = nsm.querySummary(ConnectivityManager.TYPE_MOBILE, null, desde, System.currentTimeMillis())
            try {
                val b = NetworkStats.Bucket()
                while (s.hasNextBucket()) { s.getNextBucket(b); porUid.merge(b.uid, b.rxBytes + b.txBytes, Long::plus) }
            } finally { s.close() }
        }
        return agrupar(porUid.entries.groupBy({ nombreDeUid(c, it.key) }, { it.value }).mapValues { it.value.sum() }, max)
    }

    internal fun agrupar(porNombre: Map<String, Long>, max: Int): List<GastoApp> {
        val orden = porNombre.filter { it.value > 0 && it.key != OTRAS }.entries.sortedByDescending { it.value }
        val arriba = orden.take(max).map { GastoApp(it.key, it.value) }
        val resto = orden.drop(max).sumOf { it.value } + (porNombre[OTRAS] ?: 0L).coerceAtLeast(0)
        return if (resto > 0) arriba + GastoApp(OTRAS, resto) else arriba
    }

    private fun nombreDeUid(c: Context, uid: Int): String = when (uid) {
        Process.SYSTEM_UID -> "Sistema Android"
        NetworkStats.Bucket.UID_REMOVED -> "Apps desinstaladas"
        NetworkStats.Bucket.UID_TETHERING -> "Compartir internet"
        else -> runCatching {
            val pm = c.packageManager
            pm.getPackagesForUid(uid)?.firstNotNullOfOrNull { p -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrNull() }
        }.getOrNull() ?: OTRAS
    }

    @Suppress("DEPRECATION")
    private fun total(nsm: NetworkStatsManager, tipo: Int, desde: Long, hasta: Long): Long = runCatching {
        val b: NetworkStats.Bucket = nsm.querySummaryForDevice(tipo, null, desde, hasta)
        b.rxBytes + b.txBytes
    }.getOrDefault(0L)

    /** «1,25 GB», «340 MB», «0 MB». */
    fun texto(bytes: Long): String = when {
        bytes >= 1L shl 30 -> String.format(java.util.Locale.ROOT, "%.2f GB", bytes / (1L shl 30).toDouble()).replace('.', ',')
        else -> "${bytes / (1L shl 20)} MB"
    }
}
