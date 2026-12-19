package org.arviko.connect.red

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.arviko.connect.datos.Preferencias
import kotlin.math.abs

/**
 * Pastilla flotante con la velocidad (sobre otras apps). Vista nativa y ligera, sin Compose: vive dentro
 * de [VelocidadServicio], que es quien mide. Solo muestra TrafficStats; nunca pregunta nada a ETECSA.
 */
internal class Ventanita(private val c: Context, private val alCerrar: () -> Unit) {
    private val wm = c.getSystemService(WindowManager::class.java)
    private var vista: LinearLayout? = null
    private var texto: TextView? = null
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START }

    val visible get() = vista != null

    fun mostrar(): Boolean {
        if (vista != null) return true
        if (!puede(c)) return false
        val v = construir()
        val (x, y) = posicion(c)
        params.x = x; params.y = y
        return runCatching { wm.addView(v, params); vista = v; true }.getOrElse { vista = null; false }
    }

    fun poner(bajada: Long, subida: Long) {
        if (vista != null && !puede(c)) { quitar(); alCerrar(); return }
        texto?.text = "↓ ${VelocidadServicio.texto(bajada)}\n↑ ${VelocidadServicio.texto(subida)}"
    }

    fun quitar() {
        vista?.let { v -> runCatching { wm.removeView(v) } }
        vista = null; texto = null
    }

    private fun dp(n: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, n.toFloat(), c.resources.displayMetrics).toInt()

    @SuppressLint("SetTextI18n", "ClickableViewAccessibility")
    private fun construir(): LinearLayout {
        val cara = ImageView(c).apply {
            setImageBitmap(org.arviko.connect.widget.WidgetSaldo.caraWidget(
                org.arviko.connect.core.designsystem.EstadoMascota.ALEGRE, org.arviko.connect.datos.Trajes.actual(c)))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
        }
        val t = TextView(c).apply {
            setTextColor(0xFFFFFFFF.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setLineSpacing(0f, 0.9f); text = "↓ 0 KB/s\n↑ 0 KB/s"
            setPadding(dp(6), 0, dp(4), 0)
        }
        val cerrar = TextView(c).apply {
            text = "×"; setTextColor(0xCCFFFFFF.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(6), 0, dp(2), 0)
            contentDescription = "Cerrar ventanita de velocidad"
            setOnClickListener { quitar(); alCerrar() }
        }
        texto = t
        return LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                if (cristal(c)) { setColor(0xCC0A3FB0.toInt()); setStroke(dp(1), 0x99FFFFFF.toInt()) } else setColor(0xE60A6CFF.toInt())
            }
            setPadding(dp(8), dp(5), dp(8), dp(5))
            contentDescription = "Velocidad de internet de ARVIKO. Toca para abrir la app"
            addView(cara); addView(t); addView(cerrar)
            setOnTouchListener(Arrastre())
        }
    }

    private inner class Arrastre : View.OnTouchListener {
        private val umbral = ViewConfiguration.get(c).scaledTouchSlop
        private var x0 = 0f; private var y0 = 0f; private var px = 0; private var py = 0; private var movido = false

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; px = params.x; py = params.y; movido = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - x0; val dy = e.rawY - y0
                    if (!movido && (abs(dx) > umbral || abs(dy) > umbral)) movido = true
                    if (movido) { params.x = px + dx.toInt(); params.y = py + dy.toInt(); runCatching { wm.updateViewLayout(v, params) } }
                }
                MotionEvent.ACTION_UP -> if (movido) pegarAlBorde(v) else abrirApp()
            }
            return true
        }
    }

    private fun pegarAlBorde(v: View) {
        val m = c.resources.displayMetrics
        val (x, y) = alBorde(params.x, params.y, v.width, v.height, m.widthPixels, m.heightPixels, dp(8))
        params.x = x; params.y = y
        runCatching { wm.updateViewLayout(v, params) }
        guardarPosicion(c, x, y)
    }

    private fun abrirApp() {
        c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
            runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        }
    }

    companion object {
        private fun p(c: Context) = c.getSharedPreferences(Preferencias.ARCHIVO, Context.MODE_PRIVATE)

        fun puede(c: Context) = Settings.canDrawOverlays(c)

        // Una vista de otra ventana no puede desenfocar lo de detrás con esquinas redondas: aquí solo es translúcida, con azul más hondo para que el texto blanco se lea sobre cualquier app.
        private fun cristal(c: Context) = c.getSharedPreferences("apariencia", Context.MODE_PRIVATE).getBoolean("cristal", false)

        fun alCambiarCristal(c: Context) {
            if (!activa(c)) return
            activar(c, false)
            activar(c, true)
        }
        fun activa(c: Context) = p(c).getBoolean("ventanita", false)

        fun activar(c: Context, si: Boolean) {
            p(c).edit().putBoolean("ventanita", si && puede(c)).apply()
            VelocidadServicio.refrescar(c)
        }

        private fun posicion(c: Context): Pair<Int, Int> = p(c).getInt("ventanita_x", 0) to p(c).getInt("ventanita_y", 200)
        private fun guardarPosicion(c: Context, x: Int, y: Int) = p(c).edit().putInt("ventanita_x", x).putInt("ventanita_y", y).apply()

        /** Se pega al lado más cercano; cerca de arriba o de abajo, a la esquina. */
        internal fun alBorde(x: Int, y: Int, ancho: Int, alto: Int, pantallaAncho: Int, pantallaAlto: Int, margen: Int): Pair<Int, Int> {
            val nx = if (x + ancho / 2 < pantallaAncho / 2) margen else (pantallaAncho - ancho - margen).coerceAtLeast(margen)
            val maxY = (pantallaAlto - alto - margen).coerceAtLeast(margen)
            val ny = when {
                y < pantallaAlto / 7 -> margen
                y > maxY - pantallaAlto / 7 -> maxY
                else -> y.coerceIn(margen, maxY)
            }
            return nx to ny
        }
    }
}
