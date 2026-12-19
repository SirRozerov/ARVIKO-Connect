package org.arviko.connect.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.selection.selectable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.arviko.connect.core.designsystem.AjustesApariencia
import org.arviko.connect.core.designsystem.ConnectTheme
import org.arviko.connect.core.designsystem.EstadoMascota
import org.arviko.connect.core.designsystem.esOscuro
import org.arviko.connect.core.designsystem.Iconos
import org.arviko.connect.core.designsystem.Mascota
import org.arviko.connect.core.designsystem.ModoTema

/** Ajustes (pestaña «Más»): secciones plegables con buscador, como en ARVIKO Shop. */
@Composable
fun PantallaAjustes(apariencia: AjustesApariencia, alCambiarApariencia: (AjustesApariencia) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado

    val contexto = androidx.compose.ui.platform.LocalContext.current
    var filtro by rememberSaveable { mutableStateOf("") }
    var abierta by rememberSaveable { mutableStateOf<String?>(null) }
    val bloqueo = remember { org.arviko.connect.datos.Bloqueo.de(contexto) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(e.m)) {
        val negroPuro = org.arviko.connect.core.designsystem.LocalAjustesApariencia.current.let { it.negroPuro && it.esOscuro() }
        if (negroPuro) Encabezado("Ajustes", subtitulo = "Tu línea, apariencia, privacidad y más.", mascota = EstadoMascota.ALEGRE)
        else Encabezado("Ajustes", mascota = EstadoMascota.ALEGRE)
        androidx.compose.material3.OutlinedTextField(filtro, { filtro = it.take(30) }, singleLine = true,
            placeholder = { Text("Buscar un ajuste (PIN, tema, copia…)") },
            leadingIcon = { Icon(Iconos.Info, null) }, shape = RoundedCornerShape(50), modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = org.arviko.connect.core.designsystem.Marca.Azul.copy(alpha = 0.35f),
                focusedBorderColor = org.arviko.connect.core.designsystem.Marca.AzulClaro))

        SeccionAjustes("Tu línea", Iconos.Movil, "sim historial compras recargas red señal 4g mensajes sms etecsa", filtro, abierta, { abierta = it }) {
            LocalTelefonia.current?.let { t ->
                Bloque("SIM", Iconos.Movil) {
                    Text("Con cuál consulta ARVIKO.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = e.s))
                    ElegirSim(t)
                }
            }
            TuRed()
        }

        // Historial: su propia sección desplegable, cerrada al abrir Más (Roz, 9 dic 2026).
        SeccionAjustes("Historial", Iconos.Reloj, "historial compras pedidos recargas gasto consejo consultas", filtro, abierta, { abierta = it }) {
            Historial()
        }
        SeccionAjustes("Apariencia", Iconos.Ajustes, "tema oscuro claro negro puro bateria letra tamaño grande animaciones lento inicio orden bloques esconder mover", filtro, abierta, { abierta = it }) {
        Bloque("Tema y letra", Iconos.Ajustes) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = e.s)) {
                ModoTema.entries.forEachIndexed { i, modo ->
                    SegmentedButton(selected = apariencia.modo == modo, onClick = { alCambiarApariencia(apariencia.copy(modo = modo)) },
                        shape = SegmentedButtonDefaults.itemShape(i, ModoTema.entries.size), modifier = Modifier.pulsable()) { Text(modo.titulo) }
                }
            }
            Text("Tamaño de letra", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = e.s, bottom = e.s))
            val tamanos = org.arviko.connect.core.designsystem.TamanoLetra.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                tamanos.forEachIndexed { i, t ->
                    SegmentedButton(selected = apariencia.tamanoLetra == t, onClick = { alCambiarApariencia(apariencia.copy(tamanoLetra = t)) },
                        shape = SegmentedButtonDefaults.itemShape(i, tamanos.size), modifier = Modifier.pulsable()) {
                        Text(t.titulo, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
            }
            Interruptor("Negro puro", "En el tema oscuro, fondo totalmente negro: gasta menos batería en muchas pantallas.", apariencia.negroPuro) {
                alCambiarApariencia(apariencia.copy(negroPuro = it))
            }
            val telefonoModesto = org.arviko.connect.core.designsystem.LocalGamaBaja.current
            Interruptor("Reducir animaciones",
                if (telefonoModesto) "Tu teléfono es modesto: ARVIKO ya se queda quieto solo para que todo vaya más fluido."
                else "Si la app te va lenta: ARVIKO y las pantallas se quedan quietos y todo va más fluido.",
                apariencia.reducirAnimaciones || telefonoModesto) {
                if (!telefonoModesto) alCambiarApariencia(apariencia.copy(reducirAnimaciones = it))
            }
            Interruptor("Modo cristal", "Barra de abajo, menú, saldo, botones grandes y avisos con efecto cristal azulado. Gasta más batería; con «Reducir animaciones» no desenfoca.", apariencia.cristal) {
                alCambiarApariencia(apariencia.copy(cristal = it))
                org.arviko.connect.red.Ventanita.alCambiarCristal(contexto)
            }
            FechasDeArviko()
            InterruptoresPreferencias(listOf(Triple("Modo sencillo", "Inicio con 4 botones grandes: saldo, recargar, *99 y llamar. Pensado para mayores.",
                org.arviko.connect.datos.Preferencias::modoSencillo to org.arviko.connect.datos.Preferencias::ponerModoSencillo)))
            InterruptoresPreferencias(listOf(Triple("Vibrar al terminar", "Un toque corto cuando una consulta o una compra sale bien o falla.",
                org.arviko.connect.datos.Preferencias::vibrar to org.arviko.connect.datos.Preferencias::ponerVibrar)))
            OrdenInicio()
        }
        }

        SeccionAjustes("Seguridad y privacidad", Iconos.Candado, "pin huella bloqueo seguridad privacidad capturas contraseña datos conexion ocultar tapar saldo", filtro, abierta, { abierta = it }) {
            BloqueSeguridad(bloqueo)
            InterruptoresPreferencias(listOf(Triple("Ocultar cantidades", "Tu saldo sale como •••• CUP en Inicio, en el widget y en la notificación. También se cambia con el ojo de Inicio.",
                org.arviko.connect.datos.Preferencias::ocultarMontos to org.arviko.connect.datos.Preferencias::ponerOcultarMontos),
                Triple("Volver a tapar al salir", "Si destapas el saldo con el ojo, se vuelve a tapar cuando sales de ARVIKO.",
                org.arviko.connect.datos.Preferencias::taparAlSalir to org.arviko.connect.datos.Preferencias::ponerTaparAlSalir)))
            LimiteVerificar()
            org.arviko.connect.acerca.BloquePrivacidad()
        }

        SeccionAjustes("Alertas y permisos", Iconos.Reloj, "alerta aviso recarga saldo paquetes vencen permisos notificaciones telefono", filtro, abierta, { abierta = it }) {
            Bloque("Alertas", Iconos.Info) {
                InterruptorDiaRecarga()
                InterruptorConAviso("Último saldo en la barra",
                    "Una notificación fija y silenciosa con tu último saldo, bono y datos, y hace cuánto los consultaste. Solo cambia cuando consultas tú. En la pantalla de bloqueo no enseña cantidades.",
                    org.arviko.connect.datos.NotificacionSaldo::activa, org.arviko.connect.datos.NotificacionSaldo::activar)
                AlertasDeSaldo()
                InterruptoresPreferencias(listOf(Triple("Contador de Nauta en la barra",
                    "Con Nauta abierta, el tiempo sale arriba en la barra de estado (Android 16 o más nuevo).",
                    org.arviko.connect.datos.Preferencias::contadorEnBarra to org.arviko.connect.datos.Preferencias::ponerContadorEnBarra)))
                AvisoPocoTiempoAjuste()
            }
            Bloque("Permisos", Iconos.Candado) { EstadoPermisos() }
        }

        SeccionAjustes("Conexión", Iconos.Wifi, "internet conexion wifi nauta portal velocidad barra datos red avisos ventanita flotante burbuja", filtro, abierta, { abierta = it }) {
            Bloque("Avisos de conexión", Iconos.Wifi) {
                Text("Todo apagado de serie. ARVIKO no hace pruebas de conexión propias ni consulta a ETECSA por su cuenta: solo escucha los avisos de Android.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                InterruptorConAviso("Aviso cuando hay internet",
                    "Te aviso cuando el teléfono vuelve a tener internet de verdad (Android lo comprueba). Como mucho un aviso cada 10 minutos.",
                    { org.arviko.connect.red.AvisosRed.activo(it, org.arviko.connect.red.AvisosRed.Tipo.INTERNET) },
                    { c, si -> org.arviko.connect.red.AvisosRed.activar(c, org.arviko.connect.red.AvisosRed.Tipo.INTERNET, si) })
                InterruptorConAviso("¿Entrar a Nauta?",
                    "Al conectarte a una Wi-Fi que pide iniciar sesión (como WIFI_ETECSA), te pregunto si quieres entrar. Tocar abre Nauta en ARVIKO; nunca entro solo.",
                    { org.arviko.connect.red.AvisosRed.activo(it, org.arviko.connect.red.AvisosRed.Tipo.PORTAL) },
                    { c, si -> org.arviko.connect.red.AvisosRed.activar(c, org.arviko.connect.red.AvisosRed.Tipo.PORTAL, si) })
                InterruptorConAviso("Reconectar Nauta si se cae",
                    "Solo con ARVIKO abierto en pantalla. Si la sesión que abriste aquí se cae en la misma Wi-Fi, vuelvo a entrar con la misma cuenta (hasta ${org.arviko.connect.nauta.ReconexionNauta.MAX_INTENTOS} intentos) y te aviso. Necesita saber el nombre de la Wi-Fi (permiso de ubicación mientras usas la app).",
                    org.arviko.connect.nauta.ReconexionNauta::activa, org.arviko.connect.nauta.ReconexionNauta::activar)
                InterruptorConAviso("Velocidad en la barra",
                    "Velocidad de bajada y subida arriba, en la barra. Solo con la pantalla encendida; con la pantalla apagada se para.",
                    org.arviko.connect.red.VelocidadServicio::activa, org.arviko.connect.red.VelocidadServicio::activar)
                InterruptorVentanita()
            }
        }

        SeccionAjustes("Tus datos", Iconos.Datos, "copia guardar recuperar restaurar borrar todo", filtro, abierta, { abierta = it }) {
            TusDatos()
        }

        SeccionAjustes("Ayuda", Iconos.Info, "ayuda preguntas dudas faq error temporal opcion no valida pin cobra sim nauta borrar",
            filtro, abierta, { abierta = it }) {
            Bloque("Preguntas frecuentes", Iconos.Info) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = e.xs)) {
                    Mascota(EstadoMascota.GUINO, tamano = 48.dp)
                    Text("Tranquilo, aquí te explico lo más común.", style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = e.s))
                }
                AyudaSinInternet()
            }
        }
        SeccionAjustes("Logros", Iconos.Estrella, "logros medallas premios semana recarga compra nauta", filtro, abierta, { abierta = it }) {
            Bloque("Tus logros", Iconos.Estrella) { ListaLogros() }
        }
        SeccionAjustes("Información y códigos", Iconos.Asterisco, "informacion util webs oficiales codigos avanzado ussd registro tecnico fallo depuracion", filtro, abierta, { abierta = it }) {
            InformacionUtil()
            EnlacesOficiales()
            Bloque("Avanzado", Iconos.Asterisco) { CodigosDeCompra() }
            Bloque("Registro técnico", Iconos.Info) { RegistroTecnicoVista() }
        }

        SeccionAjustes("Acerca de", Iconos.Info, "version actualizacion licencias terminos privacidad condiciones legal fallo sugerir correo mascota", filtro, abierta, { abierta = it }) {
            var verLicencias by remember { mutableStateOf(false) }
            if (verLicencias) org.arviko.connect.acerca.PantallaLicencias { verLicencias = false }
            Bloque("Acerca de", Iconos.Info) {
                Fila("Versión", org.arviko.connect.BuildConfig.VERSION_NAME)
                Fila("Licencia", "GPL-3.0 (código abierto)")
                TextButton(onClick = { verLicencias = true }, modifier = Modifier.pulsable()) { Text("Ver licencias") }
                org.arviko.connect.acerca.BotonesLegales(Modifier.padding(top = e.xs))
            Text("Mascota", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = e.s))
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = e.xs), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(e.xs)) {
                EstadoMascota.entries.forEach { estado ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Mascota(estado, tamano = 56.dp)
                        Text(estado.nombreCorto(), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
            }
        }
            Bloque("Versiones nuevas", Iconos.Importar) { org.arviko.connect.acerca.AjustesAvisoVersion() }
            org.arviko.connect.acerca.BloqueReportar()
        }

        // Siempre a la vista, como en Shop.
        org.arviko.connect.acerca.BloqueActualizacion()
        org.arviko.connect.acerca.BloqueSiguenos()
        Surface(color = ConnectTheme.estado.avisoFondo, contentColor = ConnectTheme.estado.aviso, shape = RoundedCornerShape(14.dp)) {
            Text("ARVIKO no es una app oficial de ETECSA. Solo te ayuda a usar los códigos y canales oficiales.",
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(12.dp))
        }
    }
}

private val ORDEN_SECCIONES = listOf("Tu línea", "Historial", "Apariencia", "Seguridad y privacidad", "Alertas y permisos", "Conexión",
    "Tus datos", "Ayuda")

/** Sección plegable de Ajustes. Con búsqueda, solo salen las que coinciden, ya abiertas. */
@Composable
private fun SeccionAjustes(titulo: String, icono: androidx.compose.ui.graphics.vector.ImageVector, palabras: String, filtro: String,
    abierta: String?, abrir: (String?) -> Unit, contenido: @Composable () -> Unit) {
    val buscando = filtro.isNotBlank()
    if (buscando && !coincideAjuste(filtro, titulo, palabras)) return
    val abiertaAhora = buscando || abierta == titulo
    val marca = org.arviko.connect.core.designsystem.Marca
    val oscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val acento = if (oscuro) marca.Cian else marca.Azul
    val negro = oscuro && org.arviko.connect.core.designsystem.LocalAjustesApariencia.current.negroPuro
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (negro && !abiertaAhora) null
            else androidx.compose.foundation.BorderStroke(1.dp, if (abiertaAhora) acento.copy(alpha = 0.6f) else marca.Azul.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth().aparecer(ORDEN_SECCIONES.indexOf(titulo).let { if (it < 0) 7 else it })) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .androidx_clic(enabled = !buscando, etiqueta = if (abiertaAhora) "Cerrar" else "Abrir") { abrir(if (abiertaAhora) null else titulo) }
            .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (negro) Icon(icono, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(26.dp))
            else androidx.compose.foundation.layout.Box(Modifier.size(40.dp)
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(marca.Azul, marca.AzulClaro)), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center) {
                Icon(icono, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(20.dp))
                androidx.compose.foundation.layout.Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(6.dp)
                    .background(marca.Cian, androidx.compose.foundation.shape.CircleShape))
            }
            Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp)
                .androidx_encabezado())
            val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
            val giro by androidx.compose.animation.core.animateFloatAsState(if (abiertaAhora) 270f else 90f,
                androidx.compose.animation.core.tween(if (quieta) 0 else 220), label = "flecha")
            if (!buscando) Icon(Iconos.Flecha, null, tint = if (abiertaAhora) acento else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = giro })
        }
    }
    val quieta = org.arviko.connect.core.designsystem.sinAnimaciones()
    androidx.compose.animation.AnimatedVisibility(abiertaAhora,
        enter = if (quieta) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = if (quieta) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()) {
        Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.m)) { contenido() }
    }
}

/** La búsqueda ignora mayúsculas y tildes. */
fun coincideAjuste(filtro: String, titulo: String, palabras: String): Boolean {
    fun n(x: String) = java.text.Normalizer.normalize(x, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
    val f = n(filtro.trim())
    return f.isEmpty() || f in n(titulo) || n(palabras).split(' ').any { it.startsWith(f) || f in it }
}

private fun Modifier.androidx_clic(enabled: Boolean, etiqueta: String, alTocar: () -> Unit) =
    this.clickable(enabled = enabled, onClickLabel = etiqueta, role = Role.Button, onClick = alTocar)

private fun Modifier.androidx_encabezado() = this.semantics { heading() }

/** Bloqueo con PIN y huella. */
@Composable
private fun BloqueSeguridad(bloqueo: org.arviko.connect.datos.Bloqueo) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var conPin by remember { mutableStateOf(bloqueo.activo) }
    var conHuella by remember { mutableStateOf(bloqueo.conHuella) }
    var dialogo by remember { mutableStateOf<String?>(null) }
    var olvido by remember { mutableStateOf(false) }
    val actividad = contexto as? org.arviko.connect.MainActivity
    Bloque("Seguridad", Iconos.Candado) {
        Interruptor("Bloquear con PIN", "Al abrir ARVIKO y al volver tras 1 minuto fuera. También se pide para cambiar tus cuentas Nauta.", conPin) {
            dialogo = if (it) "poner" else "quitar"
        }
        if (conPin && (actividad?.huellaFuerte() == true)) Interruptor("Desbloquear también con la huella", "Solo con huella segura del teléfono.", conHuella) {
            conHuella = it; bloqueo.conHuella = it
        }
        if (conPin) TextButton(onClick = { olvido = true }, modifier = Modifier.pulsable()) { Text("¿Olvidaste el PIN?") }
    }
    dialogo?.let { d ->
        DialogoPin(quitar = d == "quitar", bloqueo = bloqueo) {
            dialogo = null; conPin = bloqueo.activo; conHuella = bloqueo.conHuella; actividad?.protegerPantalla()
        }
    }
    if (olvido) AvisoOlvidoPin { olvido = false }
}

private fun EstadoMascota.nombreCorto() = when (this) {
    EstadoMascota.CARGANDO -> "Cargando"
    EstadoMascota.EXITO -> "Éxito"
    EstadoMascota.ERROR -> "Error"
    EstadoMascota.VACIO -> "Vacío"
    EstadoMascota.TRISTE -> "Triste"
    EstadoMascota.ALEGRE -> "Alegre"
    EstadoMascota.SORPRENDIDO -> "Sorpresa"
    EstadoMascota.DORMIDO -> "Dormido"
    EstadoMascota.CONECTANDO -> "Conectando"
    EstadoMascota.CONECTADO -> "Conectado"
    EstadoMascota.CELEBRA -> "Fiesta"
    EstadoMascota.GUINO -> "Guiño"
    EstadoMascota.RIE -> "Risa"
    EstadoMascota.SUENO -> "Sueño"
    EstadoMascota.SALTO -> "Saltito"
}

@Composable
private fun Fila(titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(valor, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Iconos.Flecha, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LimiteVerificar() {
    val contexto = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = org.arviko.connect.datos.Preferencias.version
    val seguro = remember { contexto.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure == true }
    val actual = org.arviko.connect.datos.Preferencias.limiteVerificar(contexto)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("Pedir huella para montos grandes", style = MaterialTheme.typography.bodyLarge)
        Text(if (seguro) "Antes de comprar o transferir desde ese monto, ARVIKO pide tu huella o el bloqueo del teléfono."
            else "Pon un bloqueo de pantalla en el teléfono (PIN, patrón o huella) para usar esto.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            org.arviko.connect.datos.Preferencias.LIMITES_VERIFICAR.forEach { cup ->
                androidx.compose.material3.FilterChip(selected = actual == cup, enabled = seguro || cup == 0L,
                    onClick = { org.arviko.connect.datos.Preferencias.ponerLimiteVerificar(contexto, cup) },
                    label = { Text(if (cup == 0L) "Nunca" else "Desde $cup CUP") }, modifier = Modifier.heightIn(min = 48.dp).pulsable(seguro || cup == 0L))
            }
        }
    }
}

@Composable
private fun InterruptoresPreferencias(lista: List<Triple<String, String, Pair<(android.content.Context) -> Boolean, (android.content.Context, Boolean) -> Unit>>>) {
    val contexto = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = org.arviko.connect.datos.Preferencias.version
    lista.forEach { (titulo, detalle, leerYPoner) ->
        Interruptor(titulo, detalle, leerYPoner.first(contexto)) { leerYPoner.second(contexto, it) }
    }
}

@Composable
private fun Interruptor(titulo: String, detalle: String, activo: Boolean, alCambiar: (Boolean) -> Unit) {
    // Toda la fila se puede tocar, y TalkBack la lee como un solo interruptor.
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(activo, role = Role.Switch, onValueChange = alCambiar),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = activo, onCheckedChange = null)
    }
}

/**
 * Ajustes → Avanzado → «Comprobar códigos de compra»: estado del código directo de cada plan.
 * Hasta comprobarlo en un móvil, «Contratar» abre el menú *133# (decisión de Roz, 9 dic 2026).
 */
@Composable
private fun CodigosDeCompra() {
    val c = MaterialTheme.colorScheme
    val catalogo = remember { org.arviko.connect.core.catalog.CargadorCatalogo.incluido() }
    var abierto by rememberSaveable { mutableStateOf(false) }
    val todo = remember {
        catalogo.planes.filter { org.arviko.connect.core.catalog.Canal.USSD_133 in it.canales }.map { it.nombre to it.codigoDirecto } +
            catalogo.servicios.map { it.nombre to it.codigoDirecto }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(abierto, role = Role.Button) { abierto = it },
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Comprobar códigos de compra", style = MaterialTheme.typography.bodyLarge)
            val listos = todo.count { it.second?.verificadoCampo == true }
            Text("$listos de ${todo.size} comprobados. Los demás se contratan desde el menú *133#.",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        Icon(Iconos.Flecha, contentDescription = null, tint = c.onSurfaceVariant,
            modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (abierto) 90f else 0f })
    }
    if (abierto) Column {
        todo.forEach { (nombre, directo) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (directo?.verificadoCampo == true) Etiqueta("Comprobado", ConnectTheme.estado.bienFondo, ConnectTheme.estado.bien)
                else Etiqueta("Por menú *133#", c.surfaceContainerHighest, c.onSurfaceVariant)
            }
        }
    }
}

/** Aviso del día de recarga: de verdad (se guarda y programa la alarma). Pide notificaciones al encenderlo. */
@Composable
private fun OrdenInicio() {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = org.arviko.connect.datos.BloquesInicio.version
    val orden = org.arviko.connect.datos.BloquesInicio.orden(contexto)
    val ocultos = org.arviko.connect.datos.BloquesInicio.ocultos(contexto)
    Text("Bloques del Inicio", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
    Text("Cambia el orden con las flechas o esconde los que no uses. El saldo va siempre arriba.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    orden.forEachIndexed { i, b ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(b !in ocultos, { org.arviko.connect.datos.BloquesInicio.mostrar(contexto, b, it) })
            Text(b.titulo, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = { org.arviko.connect.datos.BloquesInicio.mover(contexto, b, -1) }, enabled = i > 0, modifier = Modifier.pulsable(i > 0)) {
                androidx.compose.material3.Icon(Iconos.Flecha, "Subir ${b.titulo}", Modifier.rotate(-90f))
            }
            androidx.compose.material3.IconButton(onClick = { org.arviko.connect.datos.BloquesInicio.mover(contexto, b, 1) }, enabled = i < orden.lastIndex, modifier = Modifier.pulsable(i < orden.lastIndex)) {
                androidx.compose.material3.Icon(Iconos.Flecha, "Bajar ${b.titulo}", Modifier.rotate(90f))
            }
        }
    }
    TextButton(onClick = { org.arviko.connect.datos.BloquesInicio.restablecer(contexto) }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) {
        Text("Volver al orden de siempre")
    }
}

/** Un interruptor de algo que avisa con notificaciones: pide el permiso al encenderlo (Android 13+). */
@Composable
internal fun InterruptorConAviso(titulo: String, detalle: String, leer: (android.content.Context) -> Boolean,
    poner: (android.content.Context, Boolean) -> Unit, pedirNotificaciones: Boolean = true) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var activo by androidx.compose.runtime.remember { mutableStateOf(leer(contexto)) }
    val permiso = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { concedido ->
        activo = concedido
        poner(contexto, concedido)
    }
    Interruptor(titulo, detalle, activo) { si ->
        if (si && pedirNotificaciones && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(contexto,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permiso.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            activo = si
            poner(contexto, si)
        }
    }
}

@Composable
private fun InterruptorDiaRecarga() {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var activo by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.AvisoRecarga.activo(contexto)) }
    val permiso = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { concedido ->
        activo = concedido
        org.arviko.connect.datos.AvisoRecarga.activar(contexto, concedido)
    }
    Interruptor("Día de recarga", "Te aviso cuando ya puedas volver a recargar. Uso la fecha que ETECSA te dio en «Recarga» (*222*732#) o tus recargas apuntadas.", activo) { si ->
        if (si && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(contexto,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permiso.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            activo = si
            org.arviko.connect.datos.AvisoRecarga.activar(contexto, si)
        }
    }
    if (activo) MomentoRecarga()
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MomentoRecarga() {
    val c = androidx.compose.ui.platform.LocalContext.current
    var hora by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.AvisoRecarga.hora(c)) }
    var dias by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.AvisoRecarga.diasAntes(c)) }
    Column(Modifier.padding(start = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("¿Qué día?", style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            org.arviko.connect.datos.AvisoRecarga.DIAS_ANTES.forEach { d ->
                androidx.compose.material3.FilterChip(selected = d == dias, onClick = { dias = d; org.arviko.connect.datos.AvisoRecarga.elegir(c, hora, d) },
                    label = { Text(when (d) { 0 -> "Ese mismo día"; 1 -> "1 día antes"; else -> "$d días antes" }) }, modifier = Modifier.pulsable())
            }
        }
        Text("¿A qué hora?", style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            org.arviko.connect.datos.AvisoRecarga.HORAS.forEach { h ->
                androidx.compose.material3.FilterChip(selected = h == hora, onClick = { hora = h; org.arviko.connect.datos.AvisoRecarga.elegir(c, h, dias) },
                    label = { Text("%d:00".format(h)) }, modifier = Modifier.pulsable())
            }
        }
        Text("Android puede retrasar el aviso unos minutos para ahorrar batería.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Saldo bajo (con umbral) y paquetes por vencer: de verdad, tras las consultas que hagas tú. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AlertasDeSaldo() {
    val c = androidx.compose.ui.platform.LocalContext.current
    var saldo by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.saldoBajoActivo(c)) }
    var umbral by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.umbralCup(c)) }
    var paquetes by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.paquetesActivo(c)) }
    var pendiente by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    val aplicar = { cual: String, si: Boolean ->
        if (cual == "saldo") { saldo = si; org.arviko.connect.datos.Alertas.activarSaldoBajo(c, si) }
        else { paquetes = si; org.arviko.connect.datos.Alertas.activarPaquetes(c, si) }
    }
    val permiso = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> pendiente?.let { aplicar(it, ok) }; pendiente = null }
    val pedirOActivar = { cual: String, si: Boolean ->
        if (si && android.os.Build.VERSION.SDK_INT >= 33 && !concedido(c, android.Manifest.permission.POST_NOTIFICATIONS)) {
            pendiente = cual; permiso.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else aplicar(cual, si)
    }
    Interruptor("Saldo bajo", "Al consultar, si tu saldo baja de $umbral CUP te aviso.", saldo) { pedirOActivar("saldo", it) }
    if (saldo) Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        org.arviko.connect.datos.Alertas.UMBRALES.forEach { u ->
            androidx.compose.material3.FilterChip(selected = umbral == u, onClick = { umbral = u; org.arviko.connect.datos.Alertas.ponerUmbral(c, u) },
                label = { Text("$u CUP") }, modifier = Modifier.heightIn(min = 48.dp).pulsable())
        }
    }
    var dias by androidx.compose.runtime.remember { mutableStateOf(org.arviko.connect.datos.Alertas.diasAntes(c)) }
    Interruptor("Vencimientos", "Te aviso $dias ${if (dias == 1L) "día" else "días"} antes de que venzan tus datos, bono, minutos, SMS o tu línea.", paquetes) {
        pedirOActivar("paquetes", it)
    }
    if (paquetes) androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 8.dp).testTag("dias-antes"),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        org.arviko.connect.datos.Alertas.DIAS_OPCIONES.forEach { d ->
            androidx.compose.material3.FilterChip(selected = dias == d, onClick = { dias = d; org.arviko.connect.datos.Alertas.ponerDiasAntes(c, d) },
                label = { Text(if (d == 1L) "1 día" else "$d días") }, modifier = Modifier.heightIn(min = 48.dp).pulsable())
        }
    }
}

/** Copia de seguridad local (archivo JSON donde tú elijas, sin contraseñas) y borrar todo. */
@Composable
private fun TusDatos() {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val e = ConnectTheme.espaciado
    var mensaje by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    var borrar by androidx.compose.runtime.remember { mutableStateOf(false) }
    val io = kotlinx.coroutines.Dispatchers.IO
    fun alTerminar() { org.arviko.connect.widget.WidgetSaldo.actualizar(contexto); org.arviko.connect.datos.AvisoRecarga.reprogramar(contexto) }
    val guardar = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) alcance.launch {
            mensaje = kotlinx.coroutines.withContext(io) { runCatching {
                val json = org.arviko.connect.datos.CopiaSeguridad.aJson(org.arviko.connect.datos.CopiaSeguridad.reunir(contexto))
                contexto.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                "Copia guardada. No lleva contraseñas."
            }.getOrElse { "No se pudo guardar la copia." } }
            if (mensaje?.startsWith("Copia guardada") == true) org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.PRECAVIDO)
        }
    }
    val abrir = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) alcance.launch {
            mensaje = kotlinx.coroutines.withContext(io) { runCatching {
                val texto = contexto.contentResolver.openInputStream(uri)!!.use { s -> String(s.readBytes().take(2_000_000).toByteArray()) }
                org.arviko.connect.datos.CopiaSeguridad.restaurar(contexto, org.arviko.connect.datos.CopiaSeguridad.deJson(texto))
            }.getOrElse { "Ese archivo no es una copia de ARVIKO Connect." } }
            alTerminar()
        }
    }
    Bloque("Tus datos", Iconos.Datos) {
        Text("Todo se guarda solo en este teléfono. Haz una copia antes de cambiar de móvil: lleva tu agenda, cuentas Nauta (sin contraseña), recargas, compras, favoritos y avisos.",
            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Row(Modifier.padding(top = e.s), horizontalArrangement = Arrangement.spacedBy(e.s)) {
            OutlinedButton(onClick = { guardar.launch(org.arviko.connect.datos.CopiaSeguridad.NOMBRE_ARCHIVO) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).pulsable()) { Text("Guardar copia") }
            OutlinedButton(onClick = { abrir.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).pulsable()) { Text("Recuperar") }
        }
        OutlinedButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth().padding(top = e.xs).heightIn(min = 48.dp).pulsable()) {
            Text("Borrar todo", color = c.error)
        }
        CopiaConContrasena(alMensaje = { mensaje = it }, alTerminar = ::alTerminar)
        mensaje?.let { MensajeResultado(it, it.startsWith("Copia guardada") || it.startsWith("Copia cifrada guardada")) }
    }
    if (borrar) AlertDialog(onDismissRequest = { borrar = false },
        title = { Text("¿Borrar todo?") },
        text = { Text("Se borran de este teléfono tus cuentas Nauta, agenda, historial, favoritos y avisos. No se puede deshacer. Tu línea y tu saldo en ETECSA no cambian.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = {
            borrar = false
            alcance.launch {
                kotlinx.coroutines.withContext(io) { org.arviko.connect.datos.CopiaSeguridad.borrarTodo(contexto) }
                alTerminar(); mensaje = "Borrado."
            }
        }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Borrar todo", color = c.error) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { borrar = false }, modifier = Modifier.heightIn(min = 48.dp).pulsable()) { Text("Cancelar") } })
}

/**
 * Lo último que ARVIKO mandó a la red (código, método y SIM), para mandárnoslo si una compra falla.
 * Números, PIN, montos y códigos de recarga salen tapados; solo se guarda en este teléfono.
 */
@Composable
private fun RegistroTecnicoVista() {
    val c = MaterialTheme.colorScheme
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var lineas by remember { mutableStateOf(org.arviko.connect.telefonia.RegistroTecnico.run { iniciar(contexto); lineas() }) }
    Text("Si una compra o consulta falla, copia esto y mándanoslo. No lleva números, PIN ni montos.",
        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    if (lineas.isEmpty()) Text("Aún no hay nada.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp))
    else Text(lineas.takeLast(12).joinToString("\n"), style = MaterialTheme.typography.labelSmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
        modifier = Modifier.padding(top = 8.dp))
    var copiado by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(copiado) { if (copiado) { kotlinx.coroutines.delay(1_500); copiado = false } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        TextButton(onClick = {
            val cb = contexto.getSystemService(android.content.ClipboardManager::class.java)
            cb?.setPrimaryClip(android.content.ClipData.newPlainText("Registro técnico ARVIKO Connect", lineas.joinToString("\n")))
            copiado = true
        }, enabled = lineas.isNotEmpty(), modifier = Modifier.pulsable(lineas.isNotEmpty()).semantics { if (copiado) contentDescription = "Copiado" }) {
            if (copiado) PalomitaDibujada(descripcion = null) else Text("Copiar")
        }
        TextButton(onClick = { org.arviko.connect.telefonia.RegistroTecnico.borrar(); lineas = emptyList() }, enabled = lineas.isNotEmpty(), modifier = Modifier.pulsable(lineas.isNotEmpty())) { Text("Borrar") }
    }
}

@Composable
private fun ListaLogros() {
    val c = androidx.compose.ui.platform.LocalContext.current
    val hechos = remember { org.arviko.connect.datos.Logros.conseguidos(c) }
    Text("Se guardan solo en este teléfono.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ElegirTraje(hechos.keys)
    org.arviko.connect.datos.Logro.entries.forEach { l -> FilaLogro(l, hechos[l]) }
}

private val FORMATO_LOGRO = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.forLanguageTag("es"))

@Composable
internal fun FilaLogro(l: org.arviko.connect.datos.Logro, cuando: Long?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        .androidx_semanticaLogro(l.titulo, cuando != null)) {
        Medalla(l, cuando != null, Modifier.size(48.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(l.titulo, style = MaterialTheme.typography.titleSmall,
                color = if (cuando != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (cuando != null) l.detalle + " · " + FORMATO_LOGRO.format(java.time.Instant.ofEpochMilli(cuando).atZone(java.time.ZoneId.systemDefault()))
                else "Por conseguir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Cada logro desbloquea un traje de ARVIKO; el elegido se ve en toda la app y en el widget. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ElegirTraje(logros: Set<org.arviko.connect.datos.Logro>) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val cs = MaterialTheme.colorScheme
    @Suppress("UNUSED_VARIABLE") val vt = org.arviko.connect.datos.Trajes.version
    val actual = org.arviko.connect.datos.Trajes.elegido(c)
    Text("Trajes de ARVIKO", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
    Text("Cada logro desbloquea uno. Toca para ponérselo.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        org.arviko.connect.core.designsystem.Traje.entries.filterNot { it.deFecha }.forEach { t ->
            val libre = org.arviko.connect.datos.Trajes.desbloqueado(t, logros)
            val puesto = t == actual
            val falta = org.arviko.connect.datos.Trajes.logroDe(t)?.titulo
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (puesto) cs.primaryContainer else cs.surfaceContainerHigh)
                .selectable(selected = puesto, enabled = libre, role = androidx.compose.ui.semantics.Role.RadioButton) {
                    org.arviko.connect.datos.Trajes.elegir(c, t)
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = t.nombre + when { puesto -> ", puesto"; libre -> ""; else -> ", bloqueado: consigue $falta" }
                }
                .padding(8.dp)) {
                androidx.compose.foundation.layout.Box(Modifier.graphicsLayer { alpha = if (libre) 1f else 0.35f }) {
                    org.arviko.connect.core.designsystem.Mascota(org.arviko.connect.core.designsystem.EstadoMascota.ALEGRE, tamano = 56.dp, traje = t)
                }
                Text(t.nombre, style = MaterialTheme.typography.labelMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = if (libre) cs.onSurface else cs.onSurfaceVariant)
                Text(if (libre) (if (puesto) "Puesto" else "Disponible") else "🔒 $falta", style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

private fun Modifier.androidx_semanticaLogro(titulo: String, hecho: Boolean) =
    this.then(Modifier.semantics(mergeDescendants = true) { contentDescription = "$titulo, " + if (hecho) "conseguido" else "por conseguir" })

internal fun iconoLogro(l: org.arviko.connect.datos.Logro) = when (l) {
    org.arviko.connect.datos.Logro.PRIMERA_CONSULTA -> Iconos.Saldo
    org.arviko.connect.datos.Logro.PRIMERA_RECARGA -> Iconos.Recargar
    org.arviko.connect.datos.Logro.PRIMERA_COMPRA -> Iconos.Comprar
    org.arviko.connect.datos.Logro.PRIMERA_TRANSFERENCIA -> Iconos.Transferir
    org.arviko.connect.datos.Logro.PRIMERA_NAUTA -> Iconos.Wifi
    org.arviko.connect.datos.Logro.UNA_SEMANA -> Iconos.Estrella
    org.arviko.connect.datos.Logro.CURIOSO -> Iconos.Pregunta
    org.arviko.connect.datos.Logro.PRECAVIDO -> Iconos.Importar
    org.arviko.connect.datos.Logro.MENSAJERO -> Iconos.Mensaje
    org.arviko.connect.datos.Logro.PUNTUAL -> Iconos.Reloj
}

/** Dorada con cinta azul si se consiguió; gris con candado si falta. Vector: nítida a cualquier tamaño. */
@Composable
private fun Medalla(l: org.arviko.connect.datos.Logro, hecha: Boolean, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val oro = org.arviko.connect.core.designsystem.Marca.Oro
    val borde = if (hecha) listOf(androidx.compose.ui.graphics.Color(0xFFFFE7A3), oro, androidx.compose.ui.graphics.Color(0xFFB7862A), oro, androidx.compose.ui.graphics.Color(0xFFFFE7A3)) else listOf(cs.outlineVariant, cs.outline, cs.outlineVariant)
    val disco = if (hecha) listOf(androidx.compose.ui.graphics.Color(0xFFFFDD85), androidx.compose.ui.graphics.Color(0xFFF2B23E)) else listOf(cs.surfaceContainerHighest, cs.surfaceContainerHigh)
    val cinta = if (hecha) listOf(org.arviko.connect.core.designsystem.Marca.AzulClaro, org.arviko.connect.core.designsystem.Marca.Azul)
        else listOf(cs.outlineVariant, cs.outlineVariant)
    androidx.compose.foundation.layout.Box(modifier, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val w = size.minDimension
            val radio = w * 0.36f
            val centro = androidx.compose.ui.geometry.Offset(w / 2, w - radio - w * 0.02f)
            val tira = androidx.compose.ui.graphics.Brush.verticalGradient(cinta, 0f, centro.y)
            fun cola(x0: Float, x1: Float) = androidx.compose.ui.graphics.Path().apply {
                moveTo(x0 - w * 0.09f, 0f); lineTo(x0 + w * 0.09f, 0f); lineTo(x1 + w * 0.09f, centro.y); lineTo(x1 - w * 0.09f, centro.y); close()
            }
            drawPath(cola(w * 0.30f, w * 0.44f), tira)
            drawPath(cola(w * 0.70f, w * 0.56f), tira)
            drawCircle(androidx.compose.ui.graphics.Brush.sweepGradient(borde, centro), radio, centro)
            drawCircle(androidx.compose.ui.graphics.Brush.linearGradient(disco, centro - androidx.compose.ui.geometry.Offset(radio, radio),
                centro + androidx.compose.ui.geometry.Offset(radio, radio)), radio * 0.80f, centro)
            drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = if (hecha) 0.35f else 0.15f), radio * 0.80f, centro,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.015f))
        }
        androidx.compose.material3.Icon(iconoLogro(l), null, tint = if (hecha) androidx.compose.ui.graphics.Color(0xFF6B4300) else cs.outline,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 11.dp).size(20.dp))
        if (!hecha) androidx.compose.foundation.layout.Box(Modifier.align(Alignment.BottomEnd).size(18.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(cs.surface).padding(2.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.outline), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(Iconos.Candado, null, tint = cs.surface, modifier = Modifier.size(10.dp))
        }
    }
}


internal fun problemaContrasena(clave: String, repetida: String): String? = when {
    clave.length < org.arviko.connect.datos.CopiaCifrada.MIN_CONTRASENA -> "Usa al menos ${org.arviko.connect.datos.CopiaCifrada.MIN_CONTRASENA} caracteres."
    clave != repetida -> "Las dos contraseñas no coinciden."
    else -> null
}

/** Copia cifrada con las contraseñas Nauta: la contraseña la elige la persona y nunca se guarda. */
@Composable
private fun CopiaConContrasena(alMensaje: (String) -> Unit, alTerminar: () -> Unit) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val io = kotlinx.coroutines.Dispatchers.IO
    var pedir by androidx.compose.runtime.remember { mutableStateOf<Boolean?>(null) }
    var clave by androidx.compose.runtime.remember { mutableStateOf("") }
    var repetida by androidx.compose.runtime.remember { mutableStateOf("") }
    var archivo by androidx.compose.runtime.remember { mutableStateOf<ByteArray?>(null) }
    var trabajando by androidx.compose.runtime.remember { mutableStateOf(false) }
    var guardando by androidx.compose.runtime.remember { mutableStateOf(false) }
    var guardadaHace by androidx.compose.runtime.remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(guardadaHace) { if (guardadaHace) { kotlinx.coroutines.delay(1_500); guardadaHace = false } }
    var error by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    fun olvidar() { clave = ""; repetida = ""; archivo = null; error = null; pedir = null }
    val guardar = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val cc = clave.toCharArray()
        olvidar()
        if (uri == null) { cc.fill('\u0000'); return@rememberLauncherForActivityResult }
        alcance.launch {
            trabajando = true; guardando = true
            alMensaje(kotlinx.coroutines.withContext(io) { runCatching {
                val datos = org.arviko.connect.datos.CopiaCifrada.guardar(contexto, cc)
                contexto.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(datos) }
                "Copia cifrada guardada. Lleva tus contraseñas Nauta: guárdala junto a tu contraseña de copia."
            }.getOrElse { "No se pudo guardar la copia cifrada." }.also { cc.fill('\u0000') } }.also { m ->
                if (m.startsWith("Copia cifrada guardada")) { org.arviko.connect.datos.Logros.conseguir(contexto, org.arviko.connect.datos.Logro.PRECAVIDO); guardadaHace = true }
            })
            trabajando = false; guardando = false
        }
    }
    val abrir = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) alcance.launch {
            val bytes = kotlinx.coroutines.withContext(io) {
                runCatching { contexto.contentResolver.openInputStream(uri)!!.use { s -> s.readBytes() }.takeIf { it.size <= 4_000_000 } }.getOrNull()
            }
            if (bytes == null || !org.arviko.connect.datos.CopiaCifrada.esCifrada(bytes)) alMensaje("Ese archivo no es una copia cifrada de ARVIKO Connect.")
            else { archivo = bytes; pedir = false }
        }
    }
    Text("Con contraseña", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = ConnectTheme.espaciado.s))
    Text("Además lleva tus contraseñas Nauta, cifradas con una contraseña que eliges tú.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.padding(top = ConnectTheme.espaciado.xs), horizontalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
        BotonConEspera(when { guardando -> EstadoEspera.ESPERANDO; guardadaHace -> EstadoEspera.HECHO; else -> EstadoEspera.REPOSO },
            onClick = { pedir = true }, enabled = !trabajando, modifier = Modifier.weight(1f).testTag("copia-cifrada"),
            colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(), descripcionEspera = "Guardando la copia cifrada") {
            Text("Guardar cifrada", maxLines = 1)
        }
        OutlinedButton(onClick = { abrir.launch(arrayOf("*/*")) }, enabled = !trabajando, modifier = Modifier.weight(1f).heightIn(min = 48.dp).pulsable(!trabajando)) {
            Text("Recuperar cifrada")
        }
    }
    if (trabajando) Text("Trabajando… tarda unos segundos a propósito: así es más difícil adivinar tu contraseña.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val nueva = pedir ?: return
    AlertDialog(onDismissRequest = { if (!trabajando) olvidar() },
        title = { Text(if (nueva) "Contraseña de la copia" else "Abrir copia cifrada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ConnectTheme.espaciado.s)) {
                if (nueva) Text("Si la olvidas, la copia no se puede abrir: nadie puede recuperarla. Quien tenga el archivo y la contraseña verá tus cuentas Nauta.",
                    style = MaterialTheme.typography.bodyMedium)
                androidx.compose.material3.OutlinedTextField(clave, { clave = it; error = null }, label = { Text("Contraseña") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("clave-copia"))
                if (nueva) androidx.compose.material3.OutlinedTextField(repetida, { repetida = it; error = null }, label = { Text("Repítela") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("clave-copia-2"))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                if (trabajando) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = !trabajando, onClick = {
                if (nueva) {
                    error = problemaContrasena(clave, repetida)
                    if (error == null) guardar.launch(org.arviko.connect.datos.CopiaCifrada.NOMBRE_ARCHIVO)
                } else {
                    val datos = archivo ?: return@TextButton
                    val cc = clave.toCharArray()
                    alcance.launch {
                        trabajando = true
                        val r = kotlinx.coroutines.withContext(io) {
                            runCatching { org.arviko.connect.datos.CopiaCifrada.recuperar(contexto, datos, cc) }.also { cc.fill('\u0000') }
                        }
                        trabajando = false
                        r.onSuccess { olvidar(); alMensaje(it); alTerminar() }
                            .onFailure { error = (it as? org.arviko.connect.datos.CopiaCifrada.Error)?.message ?: "Ese archivo no es una copia de ARVIKO Connect." }
                    }
                }
            }, modifier = Modifier.pulsable(!trabajando)) { Text(if (nueva) "Elegir dónde guardar" else "Abrir") }
        },
        dismissButton = { androidx.compose.material3.TextButton(enabled = !trabajando, onClick = { olvidar() }, modifier = Modifier.pulsable(!trabajando)) { Text("Cancelar") } })
}

@Composable
private fun FechasDeArviko() {
    val c = androidx.compose.ui.platform.LocalContext.current
    var activas by remember { mutableStateOf(org.arviko.connect.datos.FechasEspeciales.activas(c)) }
    var cumple by remember { mutableStateOf(org.arviko.connect.datos.FechasEspeciales.cumple(c)) }
    var editando by remember { mutableStateOf(false) }
    Interruptor("Trajes de fechas especiales", "ARVIKO se viste solo en Navidad, San Valentín, el Día de las Madres y de los Padres, tu cumpleaños y el aniversario de la app. Al pasar la fecha vuelve tu traje.", activas) {
        activas = it; org.arviko.connect.datos.FechasEspeciales.activar(c, it)
    }
    if (activas) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Tu cumpleaños (opcional)", style = MaterialTheme.typography.bodyLarge)
            Text((cumple?.let { "${it.dayOfMonth} de ${MESES[it.monthValue - 1]}" } ?: "Sin poner") + ". Solo día y mes; se guarda solo en este teléfono y no va en la copia.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { editando = true }, modifier = Modifier.pulsable()) { Text(if (cumple == null) "Poner" else "Cambiar") }
    }
    if (editando) {
        var dia by remember { mutableStateOf(cumple?.dayOfMonth ?: 1) }
        var mes by remember { mutableStateOf(cumple?.monthValue ?: 1) }
        val maxDia = java.time.Month.of(mes).maxLength()
        if (dia > maxDia) dia = maxDia
        AlertDialog(onDismissRequest = { editando = false },
            title = { Text("Tu cumpleaños") },
            text = {
                Column {
                    Selector("Día", dia.toString(), { dia = if (dia <= 1) maxDia else dia - 1 }, { dia = if (dia >= maxDia) 1 else dia + 1 })
                    Selector("Mes", MESES[mes - 1], { mes = if (mes <= 1) 12 else mes - 1 }, { mes = if (mes >= 12) 1 else mes + 1 })
                }
            },
            confirmButton = { TextButton(onClick = {
                val nuevo = java.time.MonthDay.of(mes, dia); cumple = nuevo
                org.arviko.connect.datos.FechasEspeciales.ponerCumple(c, nuevo); editando = false
            }, modifier = Modifier.pulsable()) { Text("Guardar") } },
            dismissButton = { Row {
                if (cumple != null) TextButton(onClick = { cumple = null; org.arviko.connect.datos.FechasEspeciales.ponerCumple(c, null); editando = false }, modifier = Modifier.pulsable()) { Text("Quitar") }
                TextButton(onClick = { editando = false }, modifier = Modifier.pulsable()) { Text("Cancelar") }
            } })
    }
}

private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")

@Composable
private fun Selector(nombre: String, valor: String, menos: () -> Unit, mas: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(nombre, Modifier.weight(1f))
        TextButton(onClick = menos, modifier = Modifier.semantics { contentDescription = "$nombre anterior" }.pulsable()) { Text("−") }
        Text(valor, Modifier.width(110.dp).semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        TextButton(onClick = mas, modifier = Modifier.semantics { contentDescription = "$nombre siguiente" }.pulsable()) { Text("+") }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AvisoPocoTiempoAjuste() {
    val c = androidx.compose.ui.platform.LocalContext.current
    var umbral by remember { mutableStateOf(org.arviko.connect.nauta.AvisoPocoTiempo.umbralMin(c)) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("Aviso de poco tiempo en Nauta", style = MaterialTheme.typography.bodyLarge)
        Text("Una notificación, una sola vez por sesión, cuando a tu cuenta le quede ese tiempo. Usa el tiempo que da el portal; no consulta nada más.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            org.arviko.connect.nauta.AvisoPocoTiempo.UMBRALES_MIN.forEach { m ->
                androidx.compose.material3.FilterChip(selected = umbral == m, onClick = { umbral = m; org.arviko.connect.nauta.AvisoPocoTiempo.ponerUmbralMin(c, m) },
                    label = { Text(when { m == 0 -> "Apagado"; m < 60 -> "$m min"; else -> "${m / 60} h" }) },
                    modifier = Modifier.heightIn(min = 48.dp).pulsable())
            }
        }
    }
}

@Composable
private fun InterruptorVentanita() {
    val control = rememberControlVentanita()
    Interruptor("Ventanita de velocidad", "Una pastilla azul pequeña con la velocidad y un mini ARVIKO, encima de las otras apps. Arrástrala a donde quieras; tócala para abrir ARVIKO y la × para cerrarla. $NOTA_BATERIA_VENTANITA",
        control.activa, control::poner)
    DialogoPermisoVentanita(control)
}

/** Mensaje bajo una acción: si salió bien, con la palomita que se dibuja y una vibración de confirmación. */
@Composable
private fun MensajeResultado(texto: String, bien: Boolean) {
    val vista = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.LaunchedEffect(texto) { if (bien) vibrar(vista, true) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = ConnectTheme.espaciado.xs)) {
        if (bien) androidx.compose.runtime.key(texto) { PalomitaDibujada(Modifier.padding(end = 6.dp), descripcion = null) }
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}
