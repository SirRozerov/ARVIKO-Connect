package org.arviko.connect.nauta

/**
 * Reglas del autocompletado de ARVIKO, sin Android para poder probarlas:
 * - Solo el portal oficial de ETECSA (dominio exacto de la lista cerrada).
 * - Solo dentro del navegador o del inicio de sesión de redes Wi-Fi de Android (otra app que cargue
 *   el portal en su propia ventana podría leer la contraseña).
 * - Solo si hay un campo de contraseña: si no, no se ofrece nada.
 */
object ReglasAutocompletado {
    val DOMINIOS = setOf("secure.etecsa.net")

    val APPS = setOf(
        "com.android.captiveportallogin", "com.google.android.captiveportallogin",
        "com.android.chrome", "com.chrome.beta", "org.mozilla.firefox", "org.mozilla.fenix",
        "com.sec.android.app.sbrowser", "com.microsoft.emmx", "com.opera.browser", "com.opera.mini.native",
        "com.brave.browser", "com.huawei.browser", "com.mi.globalbrowser", "com.android.browser",
    )

    fun dominioPermitido(dominio: String?) = dominio?.lowercase()?.substringBefore(':') in DOMINIOS
}

/** Un nodo de la pantalla que se va a rellenar, reducido a lo que hace falta mirar. */
data class Nodo<I>(
    val id: I?,
    val dominio: String? = null,
    val tipoHtml: String? = null,
    val nombreHtml: String? = null,
    val pistas: List<String> = emptyList(),
    val esContrasena: Boolean = false,
    val hijos: List<Nodo<I>> = emptyList(),
)

data class Campos<I>(val usuario: I?, val contrasena: I)

object CamposLogin {
    /** Los campos de usuario y contraseña del portal; null si no se debe rellenar nada. */
    fun <I> buscar(raiz: Nodo<I>, paquete: String): Campos<I>? {
        if (paquete !in ReglasAutocompletado.APPS) return null
        val todos = mutableListOf<Nodo<I>>()
        fun recorrer(n: Nodo<I>) { todos += n; n.hijos.forEach(::recorrer) }
        recorrer(raiz)
        // Todos los dominios de la pantalla deben ser el oficial (ni uno de otro sitio).
        val dominios = todos.mapNotNull { it.dominio?.lowercase() }.toSet()
        if (dominios.isEmpty() || !dominios.all(ReglasAutocompletado::dominioPermitido)) return null
        val entradas = todos.filter { it.id != null && (it.tipoHtml != null || it.esContrasena || it.pistas.isNotEmpty()) }
        val clave = entradas.firstOrNull { it.esContrasena || it.tipoHtml.equals("password", true) || "password" in it.pistas } ?: return null
        val usuario = entradas.firstOrNull { it !== clave && (it.pistas.any { p -> p == "username" || p == "emailAddress" } ||
            it.nombreHtml?.lowercase() in setOf("username", "usuario", "user", "login")) }
            ?: entradas.takeWhile { it !== clave }.lastOrNull { it.tipoHtml?.lowercase() in setOf("text", "email", null) && !it.esContrasena }
        return Campos(usuario?.id, clave.id!!)
    }
}
