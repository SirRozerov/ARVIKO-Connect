package org.arviko.connect.nauta

import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Acceso rápido «Nauta» (la persiana de Android): con una sesión abierta desde ARVIKO, un toque la
 * cierra. Sin sesión, aparece apagado. Nunca abre sesión por su cuenta.
 */
class MosaicoNauta : TileService() {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() = pintar()

    override fun onClick() {
        if (!hayDatos(this)) { pintar(); return }
        qsTile?.apply { state = Tile.STATE_UNAVAILABLE; updateTile() }
        alcance.launch {
            val ok = NautaDirecto.cerrar(applicationContext)
            withContext(Dispatchers.Main) {
                Toast.makeText(applicationContext, if (ok) "Sesión de Nauta cerrada" else "Sesión cerrada en ARVIKO. Si sigue el saldo corriendo, ciérrala en la ventana oficial.",
                    Toast.LENGTH_LONG).show()
                pintar()
            }
        }
    }

    override fun onDestroy() { alcance.cancel(); super.onDestroy() }

    private fun pintar() {
        val t = qsTile ?: return
        val activa = hayDatos(this)
        t.state = if (activa) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Nauta"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (activa) "Tocar para cerrar" else "Sin sesión"
        t.updateTile()
    }

    companion object {
        fun hayDatos(c: Context) = SesionNauta.cuenta(c) != null
    }
}
