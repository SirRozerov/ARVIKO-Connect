package org.arviko.connect

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.arviko.connect.datos.Bloqueo
import org.arviko.connect.ui.ConnectApp
import org.arviko.connect.ui.PrimerArranque

class MainActivity : androidx.fragment.app.FragmentActivity() {
    private val bloqueo get() = Bloqueo.de(this)

    override fun onStart() {
        super.onStart(); bloqueo.alVolver(); protegerPantalla()
        org.arviko.connect.red.VelocidadServicio.iniciar(this)
    }
    override fun onStop() {
        super.onStop()
        bloqueo.alSalir()
        if (!isChangingConfigurations) org.arviko.connect.datos.Preferencias.alSalirDeLaApp(this)
    }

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

    /** Huella o el bloqueo del teléfono (PIN, patrón) antes de mover dinero por encima del límite elegido. */
    fun verificar(titulo: String, alPasar: () -> Unit) {
        val permitidos = if (android.os.Build.VERSION.SDK_INT >= 30)
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        else BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { alPasar() }
            override fun onAuthenticationError(codigo: Int, texto: CharSequence) {
                if (codigo == BiometricPrompt.ERROR_USER_CANCELED || codigo == BiometricPrompt.ERROR_CANCELED ||
                    codigo == BiometricPrompt.ERROR_NEGATIVE_BUTTON) return
                android.widget.Toast.makeText(this@MainActivity, "No se pudo comprobar que eres tú: $texto. " +
                    "Revisa el bloqueo del teléfono o cambia el límite en Más → Seguridad y privacidad.", android.widget.Toast.LENGTH_LONG).show()
            }
        }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(titulo)
            .setSubtitle("Con tu huella o el bloqueo del teléfono").setAllowedAuthenticators(permitidos).build())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pantalla completa: el contenido pasa por debajo de las barras de Android.
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            org.arviko.connect.ui.Favoritos.recibir(intent)
            org.arviko.connect.ui.IrAPestana.recibir(intent)
            val app = applicationContext
            // Fuera del hilo principal: preparar WorkManager y leer sus ajustes retrasaba el primer dibujo en móviles lentos.
            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                org.arviko.connect.acerca.AvisoVersion.programar(app)
                runCatching { org.arviko.connect.red.AvisosRed.restaurar(app) }
                // Al quitar el permiso de alarmas exactas, Android borra las que había sin avisar.
                runCatching { org.arviko.connect.nauta.AvisoNauta.restaurar(app) }
                runCatching { org.arviko.connect.widget.WidgetSaldo.actualizar(app) }
                runCatching { org.arviko.connect.ui.limpiarCompartidos(app) }
                org.arviko.connect.acerca.VersionNueva.alAbrir(app, hayInternet = org.arviko.connect.ui.conexionActual(app) != null)
            }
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
        org.arviko.connect.ui.IrAPestana.recibir(intent)
    }
}
