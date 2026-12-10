package org.arviko.connect

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import org.arviko.connect.datos.Bloqueo
import org.arviko.connect.ui.ConnectApp
import org.arviko.connect.ui.PrimerArranque

class MainActivity : androidx.fragment.app.FragmentActivity() {
    private val bloqueo get() = Bloqueo.de(this)

    override fun onStart() { super.onStart(); bloqueo.alVolver(); protegerPantalla() }
    override fun onStop() { super.onStop(); bloqueo.alSalir() }

    /** Con PIN: la app no sale en capturas ni en la vista de apps recientes. */
    fun protegerPantalla() {
        if (bloqueo.activo) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** Huella segura (clase 3); la cara en 2D no vale. */
    fun huellaFuerte() = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

    fun pedirHuella() {
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { bloqueo.desbloquearConHuella() }
        }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Desbloquear ARVIKO").setNegativeButtonText("Usar el PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG).build())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pantalla completa: el contenido pasa por debajo de las barras de Android.
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            org.arviko.connect.ui.Favoritos.recibir(intent)
            org.arviko.connect.acerca.AvisoVersion.programar(this)
            org.arviko.connect.datos.Logros.alAbrir(this)
        }
        val apariencia = org.arviko.connect.ui.AparienciaGuardada.leer(this)
        val gamaBaja = org.arviko.connect.core.designsystem.esGamaBaja(this)
        setContent {
            ConnectApp(aparienciaInicial = apariencia, primerArranque = !PrimerArranque.hecho(this),
                bloqueo = bloqueo, pedirHuella = { if (bloqueo.conHuella && huellaFuerte()) ({ pedirHuella() }) else null }, gamaBaja = gamaBaja)
        }
    }

    /** Un atajo del icono con la app ya abierta. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        org.arviko.connect.ui.Favoritos.recibir(intent)
    }
}
