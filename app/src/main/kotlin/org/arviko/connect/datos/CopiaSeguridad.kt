package org.arviko.connect.datos

import android.content.Context
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Copia de seguridad local en JSON: agenda, cuentas Nauta (SIN contraseña), historial Nauta, recargas apuntadas,
 * compras, favoritos y ajustes de avisos. Nunca lleva contraseñas, PIN ni respuestas de ETECSA.
 * Se guarda donde la persona elija con el selector de archivos de Android: nada va a la nube.
 */
data class Copia(
    val destinatarios: List<Destinatario> = emptyList(),
    val cuentas: List<CuentaSinClave> = emptyList(),
    val recargas: List<RecargaApuntada> = emptyList(),
    val compras: List<CompraApuntada> = emptyList(),
    val favoritos: List<String> = emptyList(),
    val avisos: Map<String, Any> = emptyMap(),
    val sesionesNauta: List<SesionPasada> = emptyList(),
)

data class CuentaSinClave(val usuario: String, val alias: String, val tipo: TipoCuenta)

object CopiaSeguridad {
    const val VERSION = 1
    const val NOMBRE_ARCHIVO = "arviko-connect-copia.json"
    private val AVISOS_PERMITIDOS = mapOf("saldo_bajo" to Boolean::class, "umbral_cup" to Long::class,
        "paquetes" to Boolean::class, "recarga" to Boolean::class, "dias_antes" to Long::class)

    fun aJson(c: Copia, ahoraMs: Long = System.currentTimeMillis()): String = JSONObject().apply {
        put("app", "ARVIKO Connect"); put("version", VERSION); put("creada", ahoraMs)
        put("destinatarios", JSONArray(c.destinatarios.map { JSONObject().put("numero", it.numero).put("alias", it.alias).put("usos", it.usos).put("ultimoMs", it.ultimoMs) }))
        put("cuentas_nauta", JSONArray(c.cuentas.map { JSONObject().put("usuario", it.usuario).put("alias", it.alias).put("tipo", it.tipo.name) }))
        put("recargas", JSONArray(c.recargas.map { JSONObject().put("subId", it.subId).put("dia", it.diaEpoca).put("importeCup", it.importeCup) }))
        put("compras", JSONArray(c.compras.map { JSONObject().put("subId", it.subId).put("producto", it.productoId).put("nombre", it.nombre).put("centimos", it.centimos).put("fechaMs", it.fechaMs) }))
        put("favoritos", JSONArray(c.favoritos))
        put("avisos", JSONObject(c.avisos.filterKeys { it in AVISOS_PERMITIDOS }))
        put("sesiones_nauta", JSONArray(HistorialNauta.aJson(c.sesionesNauta)))
    }.toString(2)

    /** Lee una copia. Descarta lo que no tenga la forma esperada; un archivo que no es de ARVIKO lanza error. */
    fun deJson(texto: String): Copia {
        val o = JSONObject(texto)
        require(o.optString("app") == "ARVIKO Connect") { "No es una copia de ARVIKO Connect" }
        require(o.optInt("version", 0) in 1..VERSION) { "Copia de una versión más nueva de ARVIKO" }
        fun lista(n: String) = o.optJSONArray(n)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
        return Copia(
            destinatarios = lista("destinatarios").mapNotNull { d ->
                val n = d.optString("numero")
                if (!Regex("[56]\\d{7}").matches(n)) null
                else Destinatario(n, d.optString("alias").take(40), d.optInt("usos", 1).coerceIn(1, 10_000), d.optLong("ultimoMs"))
            },
            cuentas = lista("cuentas_nauta").mapNotNull { c ->
                val u = c.optString("usuario")
                val tipo = runCatching { TipoCuenta.valueOf(c.optString("tipo")) }.getOrNull()
                if (!UsuarioNauta.valido(u) || tipo == null) null else CuentaSinClave(UsuarioNauta.normalizar(u), c.optString("alias").take(40), tipo)
            },
            recargas = lista("recargas").mapNotNull { r ->
                val imp = r.optLong("importeCup", -1)
                if (imp <= 0 || !r.has("dia")) null else RecargaApuntada(subId = r.optInt("subId", -1), diaEpoca = r.getLong("dia"), importeCup = imp)
            },
            compras = lista("compras").mapNotNull { c ->
                val cent = c.optLong("centimos", -1)
                if (cent < 0 || !c.has("fechaMs")) null
                else CompraApuntada(subId = c.optInt("subId", -1), productoId = c.optString("producto").take(40),
                    nombre = c.optString("nombre").take(60), centimos = cent, fechaMs = c.getLong("fechaMs"))
            },
            favoritos = o.optJSONArray("favoritos")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            avisos = o.optJSONObject("avisos")?.let { a ->
                AVISOS_PERMITIDOS.mapNotNull { (k, tipo) ->
                    if (!a.has(k)) null else when (tipo) {
                        Boolean::class -> a.optBoolean(k).let { k to it }
                        else -> a.optLong(k).takeIf { it in (if (k == "dias_antes") Alertas.DIAS_OPCIONES else Alertas.UMBRALES) }?.let { k to it }
                    }
                }.toMap()
            }.orEmpty(),
            sesionesNauta = HistorialNauta.deJson(o.optJSONArray("sesiones_nauta")?.toString()),
        )
    }

    suspend fun reunir(c: Context): Copia {
        val base = BaseConnect.de(c)
        val avisos = c.getSharedPreferences("avisos", Context.MODE_PRIVATE).all.filterKeys { it in AVISOS_PERMITIDOS }.mapValues { it.value!! }
        return Copia(
            destinatarios = base.destinatarios().todos(),
            cuentas = base.cuentas().todas().first().map { CuentaSinClave(it.usuario, it.alias, it.tipo) },
            recargas = base.consultas().todasRecargas(),
            compras = base.compras().lista(),
            favoritos = org.arviko.connect.ui.Favoritos.lista(c),
            avisos = avisos,
            sesionesNauta = HistorialNauta.lista(c),
        )
    }

    /** Añade la copia a lo que hay (no borra nada). Las cuentas llegan sin contraseña. Devuelve un resumen. */
    suspend fun restaurar(c: Context, copia: Copia): String {
        val base = BaseConnect.de(c)
        copia.destinatarios.forEach { base.destinatarios().guardar(it) }
        val existentes = base.cuentas().todas().first().map { it.usuario }.toSet()
        val nuevas = copia.cuentas.filter { it.usuario !in existentes }
        nuevas.forEach { RepositorioNauta.de(c).guardar(null, it.usuario, it.alias, it.tipo, null) }
        val recargasYa = base.consultas().todasRecargas().map { Triple(it.subId, it.diaEpoca, it.importeCup) }.toSet()
        copia.recargas.filter { Triple(it.subId, it.diaEpoca, it.importeCup) !in recargasYa }.forEach { base.consultas().anotar(it.copy(id = 0)) }
        val comprasYa = base.compras().lista().map { it.productoId to it.fechaMs }.toSet()
        copia.compras.filter { (it.productoId to it.fechaMs) !in comprasYa }.forEach { base.compras().apuntar(it.copy(id = 0)) }
        copia.favoritos.filter { org.arviko.connect.ui.Favoritos.valido(it) && !org.arviko.connect.ui.Favoritos.contiene(c, it) }
            .forEach { org.arviko.connect.ui.Favoritos.alternar(c, it) }
        c.getSharedPreferences("avisos", Context.MODE_PRIVATE).edit().apply {
            copia.avisos.forEach { (k, v) -> if (v is Boolean) putBoolean(k, v) else putLong(k, v as Long) }
        }.apply()
        val sesiones = HistorialNauta.anadir(c, copia.sesionesNauta)
        return buildString {
            append("Recuperado: ${copia.destinatarios.size} contactos frecuentes, ${nuevas.size} cuentas Nauta nuevas")
            append(", ${copia.recargas.size} recargas, ${copia.compras.size} compras y $sesiones sesiones Nauta.")
            if (nuevas.isNotEmpty()) append(" Escribe de nuevo la contraseña de cada cuenta Nauta: la copia no las guarda.")
        }
    }

    /** Borra todo lo de ARVIKO en este teléfono (no toca nada de ETECSA). */
    fun borrarTodo(c: Context) {
        BaseConnect.de(c).clearAllTables()
        org.arviko.connect.nauta.AvisoNauta.cancelar(c)
        listOf("avisos", "favoritos", "sesion_nauta", "sesion_nauta_directa", "apariencia", "nauta_ui", "inicio",
            UltimosNumeros.ARCHIVO, Logros.ARCHIVO, HistorialNauta.ARCHIVO, Alertas.ARCHIVO_FECHAS, org.arviko.connect.ui.NumeroPropio.ARCHIVO, Preferencias.ARCHIVO).forEach {
            c.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().apply()
        }
        org.arviko.connect.telefonia.RegistroTecnico.iniciar(c)
        org.arviko.connect.telefonia.RegistroTecnico.borrar()
        runCatching { androidx.core.content.pm.ShortcutManagerCompat.removeAllDynamicShortcuts(c) }
        ContadorSesion.terminar(c, registrar = false)
        runCatching { java.io.File(c.cacheDir, "compartir").deleteRecursively() }
        Trajes.version++
        HistorialNauta.version++
    }
}
