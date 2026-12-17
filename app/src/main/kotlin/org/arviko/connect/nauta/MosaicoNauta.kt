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
 * cierra; sin sesión, un toque entra con la última cuenta usada en ARVIKO. Solo al tocarlo: nunca entra solo.
 */
class MosaicoNauta : TileService() {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() = pintar()

    override fun onClick() {
        qsTile?.apply { state = Tile.STATE_UNAVAILABLE; updateTile() }
        if (!hayDatos(this)) { entrar(); return }
        alcance.launch {
            val r = runCatching { NautaDirecto.cerrar(applicationContext) }.getOrDefault(ResultadoCierre.SIN_RED)
            withContext(Dispatchers.Main) {
                Toast.makeText(applicationContext, NautaDirecto.mensaje(r), Toast.LENGTH_LONG).show()
                pintar()
            }
        }
    }

    private fun entrar() {
        alcance.launch {
            val texto = withContext(Dispatchers.IO) { textoEntrada(applicationContext) }
            Toast.makeText(applicationContext, texto, Toast.LENGTH_LONG).show()
            pintar()
        }
    }

    override fun onDestroy() { alcance.cancel(); super.onDestroy() }

    private fun pintar() {
        val t = qsTile ?: return
        val activa = hayDatos(this)
        t.state = if (activa) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Nauta"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (activa) "Tocar para cerrar" else "Tocar para entrar"
        t.updateTile()
    }

    companion object {
        fun hayDatos(c: Context) = SesionNauta.cuenta(c) != null

        internal suspend fun textoEntrada(c: Context): String {
            val id = org.arviko.connect.ui.ultimaCuenta(c) ?: return "Entra una vez desde la pestaña Nauta de ARVIKO y luego podrás usar este botón."
            val cuenta = runCatching { org.arviko.connect.datos.RepositorioNauta.de(c).una(id) }.getOrNull()
                ?: return "Esa cuenta ya no está en ARVIKO. Elige otra en la pestaña Nauta."
            val nombre = cuenta.alias.ifBlank { "tu cuenta" }
            return when (val r = runCatching { NautaDirecto.autenticar(c, cuenta) }.getOrElse { ResultadoLogin.SinPortal("ETECSA no responde. Vuelve a intentarlo.") }) {
                is ResultadoLogin.Conectado -> "Conectado con $nombre."
                is ResultadoLogin.Rechazado -> "ETECSA respondió: «${r.mensaje}»"
                ResultadoLogin.SinCertificado -> "ETECSA usa un certificado que Android no reconoce. Abre ARVIKO y entra con la ventana oficial."
                is ResultadoLogin.SinPortal -> r.motivo
            }
        }
    }
}
