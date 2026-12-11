package org.arviko.connect.telefonia

import android.content.Context
import android.os.SystemClock

/**
 * Ventana de ETECSA abierta: tras CUALQUIER operación de dinero (compra, transferencia, recarga, adelanto
 * o el menú *133# abierto en el marcador) ETECSA puede seguir esperando respuesta durante 60 s.
 * Mientras tanto ARVIKO no abre otra operación ni envía consultas. Se guarda en disco (sobrevive si
 * Android cierra ARVIKO) y se mide también con el tiempo real desde el encendido (cambiar la hora no la salta).
 */
object VentanaEtecsa {
    const val DURACION_MS = 60_000L
    const val TEXTO = "ETECSA puede tener abierta la ventana de la operación anterior. Ciérrala y espera un minuto antes de hacer otra."
    private const val CLAVE = "ventana"

    private fun prefs(c: Context) = c.getSharedPreferences("bloqueo_dinero", Context.MODE_PRIVATE)
    private fun encendido(c: Context): Int = runCatching {
        android.provider.Settings.Global.getInt(c.contentResolver, android.provider.Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)

    fun abrir(c: Context, ahora: Long = System.currentTimeMillis()) {
        prefs(c).edit().putLong(CLAVE, ahora).putLong("${CLAVE}_arranque", SystemClock.elapsedRealtime())
            .putInt("${CLAVE}_encendido", encendido(c)).commit()
    }

    fun abierta(c: Context, ahora: Long = System.currentTimeMillis()): Boolean = restanteMs(c, ahora) > 0

    /**
     * Cuánto falta para que se cierre, nunca más de [DURACION_MS]. En el mismo encendido manda el reloj
     * desde el encendido (cambiar la hora no alarga ni salta la espera); tras reiniciar, lo mayor entre el
     * tiempo desde el encendido y la hora guardada.
     * Un probador vio las consultas bloqueadas sin explicación: por eso el tope es absoluto.
     */
    fun restanteMs(c: Context, ahora: Long = System.currentTimeMillis(), reloj: Long = SystemClock.elapsedRealtime()): Long {
        val enMemoria = (compraAbiertaHasta - reloj).coerceIn(0L, VENTANA_COMPRA_MS)
        val p = prefs(c)
        val antes = p.getLong(CLAVE, 0L)
        if (antes == 0L) return enMemoria
        val desde = reloj - p.getLong("${CLAVE}_arranque", Long.MIN_VALUE / 2)
        val mismoEncendido = p.getInt("${CLAVE}_encendido", -2) == encendido(c) && desde >= 0
        // Tras reiniciar, al menos ha pasado el tiempo desde el encendido aunque la hora se haya atrasado.
        val pasado = if (mismoEncendido) desde else maxOf(reloj, ahora - antes)
        val enDisco = DURACION_MS - pasado
        return maxOf(enMemoria, enDisco.coerceIn(0L, DURACION_MS))
    }
}
