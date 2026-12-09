package org.arviko.connect.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Bloqueo de la app con PIN (y huella si se activa), como en ARVIKO Shop. El PIN no se guarda: solo
 * su derivación PBKDF2 con sal. Tras 5 fallos, cada intento espera más (30 s, 60 s…). Se bloquea al
 * abrir y al volver tras [MINUTOS_GRACIA] min fuera. Con bloqueo, ver o editar cuentas Nauta pide el PIN.
 */
class Bloqueo private constructor(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("seguridad", Context.MODE_PRIVATE)

    val activo get() = prefs.contains("pin_huella")
    var conHuella: Boolean
        get() = prefs.getBoolean("huella", false)
        set(v) { prefs.edit().putBoolean("huella", v).apply() }

    /** true mientras la app está tapada por la pantalla del PIN. */
    var bloqueada by mutableStateOf(activo)
        private set
    private var salioEn = 0L

    fun alSalir(ahora: Long = System.currentTimeMillis()) { salioEn = ahora }
    fun alVolver(ahora: Long = System.currentTimeMillis()) {
        if (activo && salioEn > 0 && ahora - salioEn > MINUTOS_GRACIA * 60_000L) bloqueada = true
    }

    /** Segundos que faltan para poder intentar otra vez (0 = ya se puede). */
    fun espera(): Long {
        val fallos = prefs.getInt("fallos", 0)
        if (fallos < 5) return 0
        val total = 30L shl ((fallos - 5).coerceAtMost(6))
        return esperaRestante(total, prefs.getLong("ultimo_fallo", 0), System.currentTimeMillis(),
            prefs.getLong("ultimo_fallo_mono", -1), android.os.SystemClock.elapsedRealtime())
    }

    /** Comprueba el PIN; si es correcto, desbloquea. */
    fun comprobar(pin: CharArray): Boolean {
        try {
            if (espera() > 0) return false
            val sal = prefs.getString("pin_sal", null)?.let { android.util.Base64.decode(it, android.util.Base64.NO_WRAP) } ?: return false
            val guardada = prefs.getString("pin_huella", null)?.let { android.util.Base64.decode(it, android.util.Base64.NO_WRAP) } ?: return false
            val ok = MessageDigest.isEqual(derivar(pin, sal), guardada)
            if (ok) { prefs.edit().putInt("fallos", 0).apply(); bloqueada = false }
            else prefs.edit().putInt("fallos", prefs.getInt("fallos", 0) + 1).putLong("ultimo_fallo", System.currentTimeMillis())
                .putLong("ultimo_fallo_mono", android.os.SystemClock.elapsedRealtime()).apply()
            return ok
        } finally { pin.fill('0') }
    }

    /** Desbloqueo con la huella (la comprobó el sistema). */
    fun desbloquearConHuella() { prefs.edit().putInt("fallos", 0).apply(); bloqueada = false }

    /** Solo guarda un PIN válido (4 a 8 cifras). */
    fun ponerPin(pin: CharArray): Boolean {
        try {
            if (!valido(pin)) return false
            val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }
            prefs.edit()
                .putString("pin_sal", android.util.Base64.encodeToString(sal, android.util.Base64.NO_WRAP))
                .putString("pin_huella", android.util.Base64.encodeToString(derivar(pin, sal), android.util.Base64.NO_WRAP))
                .putInt("fallos", 0).commit()
            return true
        } finally { pin.fill('0') }
    }

    fun quitarPin() {
        prefs.edit().remove("pin_sal").remove("pin_huella").remove("huella").putInt("fallos", 0).commit(); bloqueada = false
    }

    private fun derivar(pin: CharArray, sal: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, sal, 120_000, 256)
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
    }

    companion object {
        const val MINUTOS_GRACIA = 1
        @Volatile private var instancia: Bloqueo? = null
        fun de(c: Context): Bloqueo = instancia ?: synchronized(this) { instancia ?: Bloqueo(c.applicationContext).also { instancia = it } }
        /** Solo para pruebas. */
        internal fun reiniciar() { instancia = null }

        fun valido(pin: CharArray) = pin.size in 4..8 && pin.all(Char::isDigit)

        /** Espera tras un fallo: manda el mayor entre el reloj y el tiempo desde el arranque (no se puede adelantar). */
        fun esperaRestante(totalSeg: Long, fallo: Long, ahora: Long, mono: Long, monoAhora: Long): Long {
            val ms = totalSeg * 1000
            val porReloj = if (ahora < fallo) ms else fallo + ms - ahora
            val porArranque = if (mono >= 0 && monoAhora >= mono) mono + ms - monoAhora else 0
            return (maxOf(porReloj, porArranque) / 1000).coerceAtLeast(0)
        }
    }
}
