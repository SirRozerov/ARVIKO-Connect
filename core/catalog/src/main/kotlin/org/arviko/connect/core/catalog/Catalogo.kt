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
    fun incluido(): Catalogo {
        val texto = checkNotNull(CargadorCatalogo::class.java.getResource("/catalogo.json")) {
            "catalogo.json no está en el classpath"
        }.readText()
        return desdeJson(texto)
    }
}
