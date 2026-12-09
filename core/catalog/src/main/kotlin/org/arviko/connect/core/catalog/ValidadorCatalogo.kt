package org.arviko.connect.core.catalog

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Reglas del catálogo (03-modelo-datos §4). Si devuelve errores, la CI falla.
 */
object ValidadorCatalogo {
    private val MARCADORES_PERMITIDOS = setOf("numero", "pin", "importe", "codigo", "pin_actual", "pin_nuevo")
    private val MARCADOR = Regex("""\{([a-z_]+)\}""")
    private val CODIGO_USSD = Regex("""^[*#][0-9*#]*#?$""")
    private val HEX_64 = Regex("""^[0-9a-f]{64}$""")
    private val PAQUETE = Regex("""^[a-zA-Z][\w]*(\.[a-zA-Z][\w]*)+$""")

    fun validar(c: Catalogo): List<String> = buildList {
        if (c.version < 1) add("version debe ser ≥ 1")
        fecha(c.revisado, "revisado")?.let(::add)

        duplicados(c.codigos.map { it.id }, "codigo")?.let(::add)
        c.codigos.forEach { cod ->
            if (!CODIGO_USSD.matches(cod.codigo)) add("Código ${cod.id}: formato no válido «${cod.codigo}»")
            if (!https(cod.fuenteUrl)) add("Código ${cod.id}: fuente_url debe ser https")
            fecha(cod.fuenteFecha, "Código ${cod.id}: fuente_fecha")?.let(::add)
        }

        duplicados(c.plantillasOperacion.map { it.id }, "plantilla")?.let(::add)
        c.plantillasOperacion.forEach { p ->
            val desconocidos = MARCADOR.findAll(p.plantilla).map { it.groupValues[1] }.toSet() - MARCADORES_PERMITIDOS
            if (desconocidos.isNotEmpty()) add("Plantilla ${p.id}: marcadores desconocidos $desconocidos")
            if (!CODIGO_USSD.matches(MARCADOR.replace(p.plantilla, "0"))) add("Plantilla ${p.id}: formato no válido")
            if (!https(p.fuenteUrl)) add("Plantilla ${p.id}: fuente_url debe ser https")
            fecha(p.fuenteFecha, "Plantilla ${p.id}: fuente_fecha")?.let(::add)
        }

        duplicados(c.planes.map { it.id }, "plan")?.let(::add)
        c.planes.forEach { p ->
            if (p.canales.isEmpty()) add("Plan ${p.id}: sin canales de compra")
            if (p.precio <= 0) add("Plan ${p.id}: precio debe ser > 0")
            if (p.nombre.isBlank()) add("Plan ${p.id}: sin nombre")
            if (p.vigenciaDias != null && p.vigenciaDias <= 0) add("Plan ${p.id}: vigencia no válida")
            if (!https(p.fuenteUrl)) add("Plan ${p.id}: fuente_url debe ser https")
            fecha(p.fuenteFecha, "Plan ${p.id}: fuente_fecha")?.let(::add)
            if (!p.verificado && p.notaVerificacion.isNullOrBlank()) add("Plan ${p.id}: sin verificar y sin nota")
            p.codigoDirecto?.let { directo(it, "Plan ${p.id}")?.let(::add) }
            // Un código encadenado de compra es EXACTAMENTE el camino del menú: nunca la tecla de confirmar.
            p.codigoDirecto?.takeIf { it.codigo.startsWith("*133") }?.let { d ->
                val esperado = p.ruta133?.let { "*133*" + it.joinToString("*") + "#" }
                if (d.codigo != esperado) add("Plan ${p.id}: codigo_directo debe ser el camino del menú sin confirmar ($esperado)")
            }
        }

        duplicados(c.servicios.map { it.id } + c.planes.map { it.id }, "plan o servicio")?.let(::add)
        c.servicios.forEach { s ->
            if (s.canales.isEmpty()) add("Servicio ${s.id}: sin canales")
            if (s.precio != null && s.precio <= 0) add("Servicio ${s.id}: precio debe ser > 0")
            if (!https(s.fuenteUrl)) add("Servicio ${s.id}: fuente_url debe ser https")
            fecha(s.fuenteFecha, "Servicio ${s.id}: fuente_fecha")?.let(::add)
            if (!s.verificado && s.notaVerificacion.isNullOrBlank()) add("Servicio ${s.id}: sin verificar y sin nota")
            s.codigoDirecto?.let { directo(it, "Servicio ${s.id}")?.let(::add) }
            if (s.codigoDirecto != null) add("Servicio ${s.id}: los servicios solo se guían por el menú, sin código directo")
        }

        (c.planes.map { Triple("Plan ${it.id}", it.ruta133, it.canales) } + c.servicios.map { Triple("Servicio ${it.id}", it.ruta133, it.canales) })
            .forEach { (quien, ruta, canales) ->
                if (ruta != null && (ruta.isEmpty() || ruta.any { it !in 0..9 })) add("$quien: ruta_133 no válida")
                if (ruta != null && Canal.USSD_133 !in canales) add("$quien: ruta_133 sin el canal *133#")
            }
        c.infoPlanes.forEach { i ->
            if (!https(i.fuenteUrl)) add("Info «${i.texto.take(20)}»: fuente_url debe ser https")
            fecha(i.fuenteFecha, "Info: fuente_fecha")?.let(::add)
        }

        duplicados(c.infoUtil.map { it.id }, "info_util")?.let(::add)
        c.infoUtil.forEach { i ->
            if (i.numero != null && !Regex("\\d{3,12}").matches(i.numero)) add("Info ${i.id}: número no válido")
            if (i.porConfirmar && i.nota.isNullOrBlank()) add("Info ${i.id}: por confirmar sin nota")
            i.fuenteUrl?.let { if (!https(it)) add("Info ${i.id}: fuente_url debe ser https") }
        }

        // Regla RF-K2 (a): ningún código del catálogo puede ser una compra con la confirmación incluida.
        // Hoy solo se permite el menú *133# tal cual.
        c.codigos.filter { it.codigo.startsWith("*133") && it.codigo != "*133#" }
            .forEach { add("Código ${it.id}: no se permiten atajos de compra (*133 con opciones)") }

        c.appsOficiales.forEach { a ->
            if (a.paquete != null && !PAQUETE.matches(a.paquete)) add("App ${a.id}: paquete no válido")
            a.sha256Firma.filterNot { HEX_64.matches(it) }.forEach { add("App ${a.id}: huella no válida «$it»") }
            if (a.sha256Firma.isNotEmpty() && a.paquete == null) add("App ${a.id}: huella sin paquete")
            if (a.urlDescargaOficial != null && !https(a.urlDescargaOficial)) add("App ${a.id}: url de descarga debe ser https")
        }
        c.urlsOficiales.filterNot { https(it.url) }.forEach { add("URL ${it.id}: debe ser https") }
        if (c.portalWifi.dominiosAutofill.isEmpty()) add("portal_wifi.dominios_autofill vacío")
        c.portalWifi.dominiosAutofill.filterNot { it.endsWith(".etecsa.net") || it.endsWith(".etecsa.cu") }
            .forEach { add("Dominio Autofill fuera de ETECSA: $it") }
    }

    private fun directo(d: CodigoDirecto, quien: String): String? =
        if (!CODIGO_USSD.matches(d.codigo)) "$quien: codigo_directo con formato no válido «${d.codigo}»" else null

    private fun https(url: String) = url.startsWith("https://")

    private fun fecha(texto: String, campo: String): String? = try {
        LocalDate.parse(texto); null
    } catch (_: DateTimeParseException) {
        "$campo: fecha no válida «$texto» (formato aaaa-mm-dd)"
    }

    private fun duplicados(ids: List<String>, que: String): String? =
        ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            .takeIf { it.isNotEmpty() }?.let { "Ids de $que repetidos: $it" }
}
