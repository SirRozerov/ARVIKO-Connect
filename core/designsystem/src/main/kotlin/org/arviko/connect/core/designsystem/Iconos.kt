package org.arviko.connect.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Iconos de trazo dibujados aquí (24×24), como en Shop: sin la librería de iconos, la app pesa menos.
 * El color lo pone `Icon` con su `tint`.
 */
object Iconos {
    private fun icono(nombre: String, relleno: (PathBuilder.() -> Unit)? = null, trazo: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round, pathBuilder = trazo)
            if (relleno != null) path(fill = SolidColor(Color.Black), pathBuilder = relleno)
        }.build()

    private fun PathBuilder.circulo(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx - r, y1 = cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx + r, y1 = cy)
        close()
    }

    private fun PathBuilder.caja(x: Float, y: Float, w: Float, h: Float) {
        moveTo(x, y); lineTo(x + w, y); lineTo(x + w, y + h); lineTo(x, y + h); close()
    }

    val Inicio = icono("inicio") {
        moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f)
        moveTo(6f, 9.5f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 9.5f)
        moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
    }

    val Movil = icono("movil") {
        moveTo(8f, 3f); lineTo(16f, 3f); lineTo(16f, 21f); lineTo(8f, 21f); close()
        moveTo(11f, 18f); lineTo(13f, 18f)
    }

    val Comprar = icono("comprar") {
        moveTo(5f, 8f); lineTo(19f, 8f); lineTo(18f, 20f); lineTo(6f, 20f); close()
        moveTo(9f, 8f); lineTo(9f, 6f); arcTo(3f, 3f, 0f, false, true, 15f, 6f); lineTo(15f, 8f)
    }

    val Wifi = icono("wifi", relleno = { circulo(12f, 18.5f, 1.4f) }) {
        moveTo(3f, 9f); arcTo(13f, 13f, 0f, false, true, 21f, 9f)
        moveTo(6f, 12.5f); arcTo(8.5f, 8.5f, 0f, false, true, 18f, 12.5f)
        moveTo(9f, 15.5f); arcTo(4.5f, 4.5f, 0f, false, true, 15f, 15.5f)
    }

    val Mas = icono("mas", relleno = { circulo(5f, 12f, 1.6f); circulo(12f, 12f, 1.6f); circulo(19f, 12f, 1.6f) }) {}

    val Saldo = icono("saldo") {
        caja(3f, 6f, 18f, 12f)
        circulo(12f, 12f, 2.5f)
        moveTo(6f, 9f); lineTo(6f, 9f); moveTo(18f, 15f); lineTo(18f, 15f)
    }

    val Bono = icono("bono") {
        caja(4f, 10f, 16f, 10f)
        moveTo(3f, 7f); lineTo(21f, 7f); lineTo(21f, 10f); lineTo(3f, 10f); close()
        moveTo(12f, 7f); lineTo(12f, 20f)
        moveTo(12f, 7f); curveTo(10f, 3f, 6f, 4f, 8f, 7f)
        moveTo(12f, 7f); curveTo(14f, 3f, 18f, 4f, 16f, 7f)
    }

    val Datos = icono("datos") {
        moveTo(8f, 20f); lineTo(8f, 5f); moveTo(4f, 9f); lineTo(8f, 5f); lineTo(12f, 9f)
        moveTo(16f, 4f); lineTo(16f, 19f); moveTo(12f, 15f); lineTo(16f, 19f); lineTo(20f, 15f)
    }

    val Transferir = icono("transferir") {
        moveTo(4f, 8f); lineTo(19f, 8f); moveTo(15f, 4f); lineTo(19f, 8f); lineTo(15f, 12f)
        moveTo(20f, 16f); lineTo(5f, 16f); moveTo(9f, 12f); lineTo(5f, 16f); lineTo(9f, 20f)
    }

    val Recargar = icono("recargar") {
        moveTo(19f, 12f); arcTo(7f, 7f, 0f, true, true, 16.5f, 6.5f)
        moveTo(17f, 3f); lineTo(17f, 7f); lineTo(13f, 7f)
        moveTo(12f, 9f); lineTo(12f, 15f); moveTo(9f, 12f); lineTo(15f, 12f)
    }

    val Llamar = icono("llamar") {
        moveTo(5f, 4f); lineTo(9f, 4f); lineTo(10.5f, 8.5f); lineTo(8f, 10f)
        curveTo(9f, 12.5f, 11.5f, 15f, 14f, 16f)
        lineTo(15.5f, 13.5f); lineTo(20f, 15f); lineTo(20f, 19f)
        curveTo(20f, 20f, 19f, 21f, 18f, 20.5f)
        curveTo(10f, 19.5f, 4.5f, 14f, 3.5f, 6f)
        curveTo(3f, 5f, 4f, 4f, 5f, 4f); close()
    }

    val Asterisco = icono("asterisco") {
        moveTo(12f, 4f); lineTo(12f, 20f)
        moveTo(5f, 8f); lineTo(19f, 16f)
        moveTo(5f, 16f); lineTo(19f, 8f)
    }

    val Oculto = icono("oculto") {
        moveTo(3f, 12f); curveTo(6f, 6f, 18f, 6f, 21f, 12f); curveTo(18f, 18f, 6f, 18f, 3f, 12f)
        circulo(12f, 12f, 2.5f)
        moveTo(4f, 4f); lineTo(20f, 20f)
    }

    val Ojo = icono("ojo") {
        moveTo(3f, 12f); curveTo(6f, 6f, 18f, 6f, 21f, 12f); curveTo(18f, 18f, 6f, 18f, 3f, 12f)
        circulo(12f, 12f, 2.5f)
    }

    val Ajustes = icono("ajustes") {
        moveTo(4f, 7f); lineTo(20f, 7f); moveTo(4f, 17f); lineTo(20f, 17f)
        circulo(9f, 7f, 2.2f); circulo(15f, 17f, 2.2f)
    }

    val Candado = icono("candado") {
        caja(5f, 11f, 14f, 10f)
        moveTo(8f, 11f); lineTo(8f, 8f); arcTo(4f, 4f, 0f, false, true, 16f, 8f); lineTo(16f, 11f)
    }

    val Info = icono("info", relleno = { circulo(12f, 8f, 1.2f) }) {
        circulo(12f, 12f, 9f)
        moveTo(12f, 11f); lineTo(12f, 17f)
    }

    val Flecha = icono("flecha") { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) }

    val Reloj = icono("reloj") {
        circulo(12f, 12f, 8.5f)
        moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
    }

    /** Estrella de cinco puntas (favoritos). */
    val Estrella = icono("estrella") {
        val puntas = (0 until 10).map { i ->
            val r = if (i % 2 == 0) 9f else 4f
            val a = Math.toRadians(-90.0 + i * 36.0)
            (12f + r * Math.cos(a).toFloat()) to (12.5f + r * Math.sin(a).toFloat())
        }
        moveTo(puntas[0].first, puntas[0].second)
        puntas.drop(1).forEach { (x, y) -> lineTo(x, y) }
        close()
    }
    // Copiados de ARVIKO Shop (misma familia de iconos).
    val Importar = icono("importar") {
        moveTo(12f, 3.5f); lineTo(12f, 15f)
        moveTo(7f, 10.5f); lineTo(12f, 15.5f); lineTo(17f, 10.5f)
        moveTo(4.5f, 15.5f); lineTo(4.5f, 19.5f); lineTo(19.5f, 19.5f); lineTo(19.5f, 15.5f)
    }

    /** Cámara de fotos redondeada (Instagram), dibujada en trazo, en el color del tema. */
    val Instagram = icono("instagram", relleno = { circulo(16.8f, 7.2f, 0.9f) }) {
        moveTo(7f, 3.5f); lineTo(17f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7f); lineTo(20.5f, 17f); quadTo(20.5f, 20.5f, 17f, 20.5f)
        lineTo(7f, 20.5f); quadTo(3.5f, 20.5f, 3.5f, 17f); lineTo(3.5f, 7f); quadTo(3.5f, 3.5f, 7f, 3.5f); close()
        circulo(12f, 12f, 4f)
    }

    /** Globo de conversación redondo con teléfono (canal de WhatsApp). */
    val Whatsapp = icono("whatsapp") {
        moveTo(4.5f, 20f); lineTo(5.6f, 16.2f)
        arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 8.2f, y1 = 19.4f); close()
        moveTo(9f, 8.5f); quadTo(9f, 12.5f, 13f, 15f); quadTo(14.5f, 15.6f, 15.3f, 14.3f)
    }

    /** Gato-pulpo estilizado (GitHub): solo un contorno simple. */
    val Github = icono("github") {
        circulo(12f, 12f, 8.5f)
        moveTo(9.5f, 20f); lineTo(9.5f, 16.5f); moveTo(14.5f, 20f); lineTo(14.5f, 16.5f)
    }

    /** Globo terráqueo: la web del proyecto. */
    val Web = icono("web") {
        circulo(12f, 12f, 8.5f)
        moveTo(3.5f, 12f); lineTo(20.5f, 12f)
        moveTo(12f, 3.5f); quadTo(7.5f, 12f, 12f, 20.5f)
        moveTo(12f, 3.5f); quadTo(16.5f, 12f, 12f, 20.5f)
    }
    val Mensaje = icono("mensaje") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(10f, 16f); lineTo(5.5f, 20f); lineTo(5.5f, 16f); lineTo(4f, 16f); close()
    }
    val Menu = icono("menu") {
        moveTo(4f, 7f); lineTo(20f, 7f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 17f); lineTo(14f, 17f)
    }
    val Senal = icono("senal") {
        moveTo(5f, 19f); lineTo(5f, 16f); moveTo(9.5f, 19f); lineTo(9.5f, 12f); moveTo(14f, 19f); lineTo(14f, 8f); moveTo(18.5f, 19f); lineTo(18.5f, 4f)
    }
    val Pregunta = icono("pregunta", relleno = { circulo(12f, 17.5f, 1.2f) }) {
        moveTo(9f, 9f); arcTo(3f, 3f, 0f, false, true, 15f, 9f); arcTo(3f, 3f, 0f, false, true, 12.5f, 12f); lineTo(12f, 12.3f); lineTo(12f, 14f)
    }
    val Buscar = icono("buscar") { circulo(10.5f, 10.5f, 6.5f); moveTo(15.5f, 15.5f); lineTo(21f, 21f) }
    val Atras = icono("atras") { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) }
}
