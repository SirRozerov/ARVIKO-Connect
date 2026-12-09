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
        setContent { ConnectApp(primerArranque = !PrimerArranque.hecho(this)) }
    }
}
