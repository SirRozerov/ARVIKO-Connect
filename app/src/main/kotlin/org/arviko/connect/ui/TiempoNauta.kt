package org.arviko.connect.ui

import java.util.Locale

data class TiempoAro(val principal: String, val segundos: String?)

// Desde 100 h, «440:15:21» se lee mal y no cabe en el aro: horas y minutos grandes, segundos aparte.
fun tiempoAro(segundos: Long): TiempoAro {
    val s = segundos.coerceAtLeast(0)
    val h = s / 3600
    val m = (s / 60) % 60
    val r = s % 60
    return if (h < 100) TiempoAro(String.format(Locale.ROOT, "%d:%02d:%02d", h, m, r), null)
    else TiempoAro(String.format(Locale.ROOT, "%d h %02d min", h, m), String.format(Locale.ROOT, "%02d s", r))
}

fun pastillasSinRepetir(alias: String, pastillas: List<String>): List<String> =
    pastillas.distinctBy { it.trim().lowercase() }.filterNot { it.trim().equals(alias.trim(), ignoreCase = true) }
