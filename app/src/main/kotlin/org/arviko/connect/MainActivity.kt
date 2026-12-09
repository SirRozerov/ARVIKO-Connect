package org.arviko.connect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.arviko.connect.ui.ConnectApp
import org.arviko.connect.ui.PrimerArranque

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pantalla completa: el contenido pasa por debajo de las barras de Android.
        enableEdgeToEdge()
        if (savedInstanceState == null) org.arviko.connect.ui.Favoritos.recibir(intent)
        val apariencia = org.arviko.connect.ui.AparienciaGuardada.leer(this)
        setContent { ConnectApp(aparienciaInicial = apariencia, primerArranque = !PrimerArranque.hecho(this)) }
    }

    /** Un atajo del icono con la app ya abierta. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        org.arviko.connect.ui.Favoritos.recibir(intent)
    }
}
