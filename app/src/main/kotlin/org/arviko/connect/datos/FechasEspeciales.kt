package org.arviko.connect.datos

import android.content.Context
import org.arviko.connect.core.designsystem.Traje
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.TemporalAdjusters

/**
 * Trajes que ARVIKO se pone solo en fechas especiales (sin fechas políticas). Pasada la fecha vuelve
 * el traje elegido. El cumpleaños es opcional y se guarda solo en este teléfono, fuera de la copia.
 */
object FechasEspeciales {
    const val ARCHIVO = "fechas"

    private fun p(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun activas(c: Context) = p(c).getBoolean("activas", true)
    fun activar(c: Context, si: Boolean) { p(c).edit().putBoolean("activas", si).apply(); Trajes.version++; org.arviko.connect.widget.WidgetSaldo.actualizar(c) }

    fun cumple(c: Context): MonthDay? = p(c).getString("cumple", null)?.let { runCatching { MonthDay.parse(it) }.getOrNull() }
    fun ponerCumple(c: Context, dia: MonthDay?) {
        p(c).edit().apply { if (dia == null) remove("cumple") else putString("cumple", dia.toString()) }.apply()
        Trajes.version++; org.arviko.connect.widget.WidgetSaldo.actualizar(c)
    }

    fun instalacion(c: Context): LocalDate? = runCatching {
        val ms = c.packageManager.getPackageInfo(c.packageName, 0).firstInstallTime
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    }.getOrNull()

    /** El 29 de febrero, en los años que no lo tienen, se celebra el 28. */
    internal fun esElDia(dia: MonthDay, hoy: LocalDate): Boolean =
        if (dia == MonthDay.of(2, 29) && !hoy.isLeapYear) hoy.monthValue == 2 && hoy.dayOfMonth == 28 else MonthDay.from(hoy) == dia

    internal fun diaDeLasMadres(anio: Int): LocalDate = LocalDate.of(anio, 5, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.SUNDAY))
    internal fun diaDeLosPadres(anio: Int): LocalDate = LocalDate.of(anio, 6, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.SUNDAY))

    internal fun esNavidad(hoy: LocalDate): Boolean =
        (hoy.monthValue == 12 && hoy.dayOfMonth >= 20) || (hoy.monthValue == 1 && hoy.dayOfMonth <= 6)

    /** Lo personal (cumpleaños, aniversario de instalación) gana a las fiestas de todos. */
    internal fun trajeDe(hoy: LocalDate, cumple: MonthDay?, instalacion: LocalDate?): Traje? = when {
        cumple != null && esElDia(cumple, hoy) -> Traje.GORRO_FIESTA
        instalacion != null && hoy.year > instalacion.year && esElDia(MonthDay.from(instalacion), hoy) -> Traje.GORRO_FIESTA
        esNavidad(hoy) -> Traje.GORRO_NAVIDAD
        hoy.monthValue == 2 && hoy.dayOfMonth == 14 -> Traje.CORAZON
        hoy == diaDeLasMadres(hoy.year) -> Traje.FLOR
        hoy == diaDeLosPadres(hoy.year) -> Traje.CORBATA
        else -> null
    }

    fun deHoy(c: Context, hoy: LocalDate = LocalDate.now()): Traje? =
        if (activas(c)) trajeDe(hoy, cumple(c), instalacion(c)) else null

    fun borrar(c: Context) = p(c).edit().clear().commit()
}
