package org.arviko.connect.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.arviko.connect.R
import org.arviko.connect.core.model.TipoConsulta
import org.arviko.connect.core.parser.EstadoRecarga
import org.arviko.connect.datos.AvisoRecarga
import org.arviko.connect.datos.BaseConnect
import org.arviko.connect.telefonia.Sims
import org.arviko.connect.ui.FECHA_CORTA
import org.arviko.connect.ui.principalDe
import org.arviko.connect.ui.texto
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Lo que enseña el widget (puro, para probarlo sin pantalla de inicio). */
data class DatosWidget(val saldo: String, val bono: String, val recarga: String, val actualizado: String, val datos: String = "")

/**
 * Widget de la pantalla de inicio: saldo, bono y fecha de recarga de la última consulta, con su hora.
 * No consulta nada por su cuenta (ningún USSD sin que la persona lo pida): tocarlo abre ARVIKO.
 */
class WidgetSaldo : AppWidgetProvider() {
    override fun onUpdate(c: Context, am: AppWidgetManager, ids: IntArray) {
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { pintar(c.applicationContext, am, ids) } finally { fin.finish() }
        }
    }

    companion object {
        private val HORA = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("es"))

        /** Tras cada consulta: repinta los widgets que haya. */
        fun actualizar(c: Context) {
            org.arviko.connect.datos.NotificacionSaldo.actualizar(c)
            val app = c.applicationContext
            val am = AppWidgetManager.getInstance(app) ?: return
            val ids = am.getAppWidgetIds(ComponentName(app, WidgetSaldo::class.java))
            val mini = am.getAppWidgetIds(ComponentName(app, WidgetMini::class.java))
            val arviko = am.getAppWidgetIds(ComponentName(app, WidgetArviko::class.java))
            if (ids.isEmpty() && mini.isEmpty() && arviko.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch { runCatching { pintar(app, am, ids, mini, arviko) } }
        }

        /** «Datos: 2 GB · vence 13 nov» (vacío si nunca se consultó). */
        fun lineaDatos(datos: String?, fechaMs: Long? = null): String {
            val p = principalDe(TipoConsulta.DATOS, datos, fechaMs) ?: return if (datos != null) "Datos: sin plan" else ""
            return "Datos: " + p.cantidad.texto() + (p.vence?.let { " · vence ${FECHA_CORTA.format(it)}" } ?: "")
        }

        fun datos(saldo: String?, bono: String?, estado: EstadoRecarga?, ultimaMs: Long?, zona: ZoneId = ZoneId.systemDefault(),
            datosPlan: String? = null, datosPlanMs: Long? = null) = DatosWidget(
            saldo = principalDe(TipoConsulta.SALDO, saldo)?.cantidad?.texto() ?: "—",
            bono = principalDe(TipoConsulta.BONO, bono)?.cantidad?.texto() ?: "—",
            recarga = when (estado) {
                is EstadoRecarga.Bloqueada -> "Recarga desde el ${FECHA_CORTA.format(estado.desde)}" + if (estado.estimado) " (estimado)" else ""
                is EstadoRecarga.Disponible -> "Ya puedes recargar" + if (estado.estimado) " (estimado)" else ""
                is EstadoRecarga.SinInterpretar -> "Abre ARVIKO para ver la recarga"
                null -> "Abre ARVIKO para consultar"
            },
            actualizado = ultimaMs?.let { "Consultado el " + HORA.format(Instant.ofEpochMilli(it).atZone(zona)) } ?: "Sin consultas todavía",
            datos = lineaDatos(datosPlan, datosPlanMs),
        )

        fun ocultarMontos(d: DatosWidget): DatosWidget {
            fun tapar(t: String) = Regex("""^[^A-Za-z]+(CUP|USD|MLC)$""").find(t.trim())?.let { "${org.arviko.connect.datos.MONTO_OCULTO} ${it.groupValues[1]}" } ?: t
            return d.copy(saldo = tapar(d.saldo), bono = tapar(d.bono))
        }

        /** Línea del widget pequeño: los datos si se consultaron; si no, la recarga. */
        fun lineaMini(d: DatosWidget): String = d.datos.ifEmpty { d.recarga }

        internal suspend fun pintar(c: Context, am: AppWidgetManager, ids: IntArray, mini: IntArray = IntArray(0), arviko: IntArray = IntArray(0)) {
            val subId = Sims.elegida(c, Sims.lista(c))?.subId ?: -1
            val ultimas = BaseConnect.de(c).consultas().ultimas(subId).first().associateBy { it.tipo }
            val saldo = ultimas[TipoConsulta.SALDO.name]
            val bono = ultimas[TipoConsulta.BONO.name]
            val d = datos(saldo?.respuesta, bono?.respuesta, AvisoRecarga.estadoActual(c),
                listOfNotNull(saldo?.fechaMs, bono?.fechaMs).maxOrNull(), datosPlan = ultimas[TipoConsulta.DATOS.name]?.respuesta,
                datosPlanMs = ultimas[TipoConsulta.DATOS.name]?.fechaMs)
                .let { if (org.arviko.connect.datos.Preferencias.ocultarMontos(c)) ocultarMontos(it) else it }
            val abrir = c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                PendingIntent.getActivity(c, 2, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            }
            val v = RemoteViews(c.packageName, R.layout.widget_saldo).apply {
                setTextViewText(R.id.widget_saldo, d.saldo)
                setTextViewText(R.id.widget_bono, d.bono)
                setTextViewText(R.id.widget_recarga, d.recarga)
                setTextViewText(R.id.widget_datos, d.datos)
                setViewVisibility(R.id.widget_datos, if (d.datos.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE)
                setTextViewText(R.id.widget_actualizado, d.actualizado)
                // Nauta: conectado con el tiempo restante (cuenta atrás) o el que llevas.
                val inicio = org.arviko.connect.datos.ContadorSesion.inicio(c)
                setViewVisibility(R.id.widget_nauta, if (inicio != null) android.view.View.VISIBLE else android.view.View.GONE)
                if (inicio != null) {
                    val ahora = System.currentTimeMillis()
                    val fin = org.arviko.connect.nauta.SesionNauta.restante(c)?.let { (seg, en) -> en + seg * 1000 }?.takeIf { it > ahora }
                    val base = android.os.SystemClock.elapsedRealtime() + ((fin ?: inicio) - ahora)
                    setTextViewText(R.id.widget_nauta_texto, textoNautaWidget(fin?.let { (it - ahora) / 1000 }))
                    setChronometer(R.id.widget_nauta_tiempo, base, null, true)
                    setChronometerCountDown(R.id.widget_nauta_tiempo, fin != null)
                }
                abrir?.let { setOnClickPendingIntent(R.id.widget_raiz, it) }
            }
            ids.forEach { am.updateAppWidget(it, v) }
            if (mini.isNotEmpty()) {
                val m = RemoteViews(c.packageName, R.layout.widget_mini).apply {
                    setTextViewText(R.id.mini_saldo, d.saldo)
                    setTextViewText(R.id.mini_linea, lineaMini(d))
                    setContentDescription(R.id.mini_raiz, "Saldo ${d.saldo}. ${lineaMini(d)}. ${d.actualizado}. Toca para abrir ARVIKO.")
                    abrir?.let { setOnClickPendingIntent(R.id.mini_raiz, it) }
                }
                mini.forEach { am.updateAppWidget(it, m) }
            }
            if (arviko.isNotEmpty()) {
                val estado = org.arviko.connect.ui.caraSaldo(saldo?.respuesta)
                val cara = caraWidget(estado, org.arviko.connect.datos.Trajes.actual(c))
                val fecha = saldo?.fechaMs?.let { "Consultado el " + HORA.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: "Toca para consultar"
                val a = vistaArviko(c, estado, cara, d.saldo, fecha).apply { abrir?.let { setOnClickPendingIntent(R.id.arviko_raiz, it) } }
                arviko.forEach { am.updateAppWidget(it, a) }
            }
        }

        fun vistaArviko(c: Context, estado: org.arviko.connect.core.designsystem.EstadoMascota, cara: android.graphics.Bitmap, saldo: String,
            fecha: String) = RemoteViews(c.packageName, R.layout.widget_arviko).apply {
            setImageViewBitmap(R.id.arviko_cara, cara)
            setTextViewText(R.id.arviko_saldo, saldo)
            setTextViewText(R.id.arviko_fecha, fecha)
            setContentDescription(R.id.arviko_raiz, "${estado.descripcion}. Saldo $saldo. $fecha. Toca para abrir ARVIKO.")
        }

        /** 32×32 ampliado sin suavizar: los píxeles se ven nítidos y el bitmap pesa poco (~64 KB). */
        fun caraWidget(estado: org.arviko.connect.core.designsystem.EstadoMascota, traje: org.arviko.connect.core.designsystem.Traje): android.graphics.Bitmap =
            android.graphics.Bitmap.createScaledBitmap(
                org.arviko.connect.core.designsystem.fotograma(estado, 0, traje).asAndroidBitmap(), 128, 128, false)
    }
}

/** Widget pequeño (2×1): saldo y datos (o recarga). Igual que el grande, nunca consulta solo. */
class WidgetMini : AppWidgetProvider() {
    override fun onUpdate(c: Context, am: AppWidgetManager, ids: IntArray) {
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { WidgetSaldo.pintar(c.applicationContext, am, IntArray(0), ids) } finally { fin.finish() }
        }
    }
}

// El cronómetro de Android pinta «440:15:21»; con tantas horas se acorta la etiqueta para que quepa en 250 dp.
fun textoNautaWidget(restanteSeg: Long?): String = when {
    restanteSeg == null -> "Nauta conectado · "
    restanteSeg >= 100 * 3600 -> "Nauta · quedan "
    else -> "Nauta · te quedan "
}

/** Widget 2×2: la cara de ARVIKO según el último saldo, con su traje. Nunca consulta solo. */
class WidgetArviko : AppWidgetProvider() {
    override fun onUpdate(c: Context, am: AppWidgetManager, ids: IntArray) {
        val fin = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { WidgetSaldo.pintar(c.applicationContext, am, IntArray(0), IntArray(0), ids) } finally { fin.finish() }
        }
    }
}
