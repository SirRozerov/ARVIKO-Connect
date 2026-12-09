package org.arviko.connect.core.catalog

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.arviko.connect.core.model.Moneda

/**
 * Catálogo de códigos, planes y canales oficiales de ETECSA (03-modelo-datos §4).
 * Viaja dentro del APK: nunca se descarga (decisión D7).
 */
@Serializable
data class Catalogo(
    val version: Int,
    val revisado: String,
    val codigos: List<CodigoUssd>,
    @SerialName("plantillas_operacion") val plantillasOperacion: List<PlantillaOperacion>,
    val planes: List<Plan>,
    @SerialName("apps_oficiales") val appsOficiales: List<AppOficial>,
    @SerialName("urls_oficiales") val urlsOficiales: List<UrlOficial>,
    @SerialName("portal_wifi") val portalWifi: PortalWifi,
    /** Servicios de la línea que se activan o desactivan por *133# (Plan Amigo, tarifa por consumo). */
    val servicios: List<Servicio> = emptyList(),
    /** Datos oficiales para la ficha de cada plan (vigencia, acumulación, orden de consumo…). */
    @SerialName("info_planes") val infoPlanes: List<InfoPlan> = emptyList(),
    /** Información útil: atención al cliente, reglas de ETECSA en lenguaje sencillo. */
    @SerialName("info_util") val infoUtil: List<InfoUtil> = emptyList(),
)

@Serializable
data class InfoUtil(
    val id: String,
    val titulo: String,
    val texto: String,
    /** Número para marcar (se abre el marcador; nunca se llama solo). */
    val numero: String? = null,
    @SerialName("fuente_url") val fuenteUrl: String? = null,
    @SerialName("fuente_fecha") val fuenteFecha: String? = null,
    @SerialName("por_confirmar") val porConfirmar: Boolean = false,
    val nota: String? = null,
)

@Serializable
data class InfoPlan(
    val texto: String,
    val categorias: List<CategoriaPlan>,
    @SerialName("fuente_url") val fuenteUrl: String,
    @SerialName("fuente_fecha") val fuenteFecha: String,
)

enum class TipoCodigo { CONSULTA, MENU, OPERACION, MARCADOR }

@Serializable
data class CodigoUssd(
    val id: String,
    val codigo: String,
    val tipo: TipoCodigo,
    @SerialName("fuente_url") val fuenteUrl: String,
    @SerialName("fuente_fecha") val fuenteFecha: String,
    @SerialName("verificado_campo") val verificadoCampo: Boolean = false,
)

@Serializable
data class PlantillaOperacion(
    val id: String,
    val plantilla: String,
    @SerialName("fuente_url") val fuenteUrl: String,
    @SerialName("fuente_fecha") val fuenteFecha: String,
    @SerialName("verificado_campo") val verificadoCampo: Boolean = false,
)

enum class CategoriaPlan { DATOS, VOZ, SMS, COMBINADO, TODUS, EXTRA, HOGAR, NAUTA_PLUS }

/** Canal por el que el usuario compra el plan. ARVIKO solo abre el canal; nunca compra. */
enum class Canal { USSD_133, TRANSFERMOVIL, MITRANSFER, ENZONA, SERVICIOS_EN_LINEA, PORTAL_NAUTA, OFICINA_COMERCIAL }

@Serializable
data class Contenido(
    @SerialName("datos_mb") val datosMb: Long? = null,
    @SerialName("datos_nacionales_mb") val datosNacionalesMb: Long? = null,
    @SerialName("voz_min") val vozMin: Int? = null,
    val sms: Int? = null,
    val horas: Int? = null,
    @SerialName("velocidad_mbps") val velocidadMbps: Double? = null,
    val nota: String? = null,
)

@Serializable
data class Plan(
    val id: String,
    val categoria: CategoriaPlan,
    val nombre: String,
    val precio: Double,
    val moneda: Moneda,
    val contenido: Contenido,
    @SerialName("vigencia_dias") val vigenciaDias: Int? = null,
    val canales: List<Canal>,
    @SerialName("fuente_url") val fuenteUrl: String,
    @SerialName("fuente_fecha") val fuenteFecha: String,
    /** false: el precio viene de una fuente secundaria y falta confirmarlo con ETECSA («precio por confirmar»). */
    val verificado: Boolean = true,
    @SerialName("nota_verificacion") val notaVerificacion: String? = null,
    /** Código USSD directo para contratarlo. Solo se usa con verificado_campo = true (comprobado en un móvil). */
    @SerialName("codigo_directo") val codigoDirecto: CodigoDirecto? = null,
    /** Teclas a pulsar en el menú *133# hasta el producto (sin la confirmación final). */
    @SerialName("ruta_133") val ruta133: List<Int>? = null,
    /** true: la ruta se deduce por el orden del menú, no se vio la tecla pulsada. */
    @SerialName("ruta_deducida") val rutaDeducida: Boolean = false,
    /** Texto exacto de la opción en el menú de ETECSA. */
    @SerialName("texto_etecsa") val textoEtecsa: String? = null,
    /** Pregunta de confirmación que muestra ETECSA, si se ha visto. */
    @SerialName("confirmacion_etecsa") val confirmacionEtecsa: String? = null,
    /** De dónde sale la ruta (p. ej. «captura *133# 2026-12-09»). */
    val fuente: String? = null,
)

/**
 * Código que contrata un plan sin recorrer el menú *133#. Aun verificado, ARVIKO enseña antes un
 * resumen y la confirmación final la hace la persona en el menú de ETECSA: nunca se compra sin confirmar.
 */
@Serializable
data class CodigoDirecto(
    val codigo: String,
    @SerialName("verificado_campo") val verificadoCampo: Boolean = false,
)

enum class GrupoServicio { PLAN_AMIGO, TARIFA_CONSUMO }

enum class AccionServicio { ACTIVAR, DESACTIVAR, CONSULTAR, ANADIR, QUITAR }

@Serializable
data class Servicio(
    val id: String,
    val grupo: GrupoServicio,
    val accion: AccionServicio,
    val nombre: String,
    val descripcion: String? = null,
    /** null: sin coste conocido. */
    val precio: Double? = null,
    val moneda: Moneda = Moneda.CUP,
    val canales: List<Canal>,
    @SerialName("fuente_url") val fuenteUrl: String,
    @SerialName("fuente_fecha") val fuenteFecha: String,
    val verificado: Boolean = true,
    @SerialName("nota_verificacion") val notaVerificacion: String? = null,
    @SerialName("codigo_directo") val codigoDirecto: CodigoDirecto? = null,
    /** Teclas a pulsar en el menú *133# hasta el producto (sin la confirmación final). */
    @SerialName("ruta_133") val ruta133: List<Int>? = null,
    /** true: la ruta se deduce por el orden del menú, no se vio la tecla pulsada. */
    @SerialName("ruta_deducida") val rutaDeducida: Boolean = false,
    /** Texto exacto de la opción en el menú de ETECSA. */
    @SerialName("texto_etecsa") val textoEtecsa: String? = null,
    /** Pregunta de confirmación que muestra ETECSA, si se ha visto. */
    @SerialName("confirmacion_etecsa") val confirmacionEtecsa: String? = null,
    /** De dónde sale la ruta (p. ej. «captura *133# 2026-12-09»). */
    val fuente: String? = null,
)

@Serializable
data class AppOficial(
    val id: String,
    val nombre: String,
    /** null mientras no se confirme con el APK oficial [T]. */
    val paquete: String? = null,
    /** Huellas SHA-256 del certificado de firma (hex, minúsculas). Vacía = sin verificar. */
    @SerialName("sha256_firma") val sha256Firma: List<String> = emptyList(),
    @SerialName("url_descarga_oficial") val urlDescargaOficial: String? = null,
)

@Serializable
data class UrlOficial(val id: String, val nombre: String, val url: String)

@Serializable
data class PortalWifi(@SerialName("dominios_autofill") val dominiosAutofill: List<String>)

object CargadorCatalogo {
    private val json = Json { ignoreUnknownKeys = false }

    fun desdeJson(texto: String): Catalogo = json.decodeFromString(Catalogo.serializer(), texto)

    /** Catálogo incluido en el módulo (en la app irá en assets). */
    /**
     * El catálogo que viene con la app. Se lee y analiza UNA sola vez (antes, cada pantalla lo volvía a
     * leer del APK en el hilo principal: era lo que más frenaba al cambiar de pestaña en móviles modestos).
     */
    fun incluido(): Catalogo = cache

    private val cache: Catalogo by lazy {
        val texto = checkNotNull(CargadorCatalogo::class.java.getResource("/catalogo.json")) {
            "catalogo.json no está en el classpath"
        }.readText()
        desdeJson(texto)
    }
}
