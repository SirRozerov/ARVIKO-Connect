package org.arviko.connect.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import org.arviko.connect.core.designsystem.Iconos

/**
 * Ayuda sin internet. Solo cuenta lo que hace ARVIKO y lo que se ha comprobado: nada de precios,
 * plazos ni costos de ETECSA que no estén confirmados.
 */
internal val PREGUNTAS = listOf(
    "¿ARVIKO cobra algo?" to "No. ARVIKO no te cobra nada ni tiene anuncios. Lo que compras lo cobra ETECSA de tu saldo, al precio que te dice ETECSA antes de confirmar.",
    "¿Puede ARVIKO comprar sin que yo quiera?" to "No. Primero confirmas en ARVIKO y luego ETECSA te pregunta «Marque 1 para confirmar». Si no marcas 1, no se compra.",
    "¿Por qué pide el permiso «Teléfono»?" to "Para preguntar a ETECSA tu saldo y tus datos con tu SIM, y para abrir las compras en la SIM que elegiste. Sin el permiso, se abre el marcador y lo envías tú.",
    "Tengo dos SIM, ¿cuál usa?" to "La que eliges arriba en Inicio. Si el teléfono no deja saber cuál es, ARVIKO abre el marcador para que elijas tú.",
    "Sale «Error Temporal»" to "ETECSA está ocupada en ese momento. Espera unos minutos y vuelve a tocar. ARVIKO no repite compras ni transferencias por su cuenta.",
    "Sale «Opción no válida» al comprar" to "Suele pasar si ETECSA aún tenía abierta otra consulta. Espera un minuto y vuelve a intentarlo. Si se repite, ve a Más → Información y códigos, copia el «Registro técnico» y repórtalo.",
    "¿Dónde quedan mis cuentas Nauta?" to "Solo en este teléfono, con la contraseña cifrada. Al actualizar ARVIKO se conservan. No van a copias de Google ni pasan a otro teléfono.",
    "¿Cómo cierro la sesión Nauta?" to "En la pestaña Nauta, «Cerrar sesión». Puedes poner un aviso de tiempo para que ARVIKO te avise o la cierre sola.",
    "¿Guarda mi PIN de transferencia?" to "No. El PIN y el código de la tarjeta de recarga solo se usan en ese momento y se borran. Nunca se guardan ni salen en el registro técnico.",
    "El historial dice «Pedido»" to "ARVIKO apunta lo que envías a ETECSA. Si no confirmaste o ETECSA no lo aceptó, no se cobró: el SMS de ETECSA es el que vale.",
    "¿Cómo borro todo?" to "Más → Tus datos, «Borrar todo». Se borra lo de ARVIKO en este teléfono; tu línea y tu saldo en ETECSA no cambian.",
    "¿ARVIKO es de ETECSA?" to "No. ARVIKO no es una app oficial de ETECSA: solo te ayuda a usar sus códigos y canales oficiales.",
)

// Solo mensajes que ETECSA mandó de verdad en las pruebas (9–11 dic 2026). No añadir ninguno sin verlo en un teléfono.
internal val GUIA_ERRORES = listOf(
    "«Error Temporal»" to "ETECSA estaba ocupada y no atendió el código. No se cobró nada. Espera un minuto y vuelve a tocar. ARVIKO lo reintenta una sola vez en consultas, nunca en compras ni transferencias.",
    "«Opción no válida»" to "ETECSA no entendió la opción, casi siempre porque aún tenía abierta la operación anterior. No se compró nada. Espera un minuto y vuelve a intentarlo. Si se repite, copia el «Registro técnico» (Más → Información y códigos) y repórtalo.",
    "«Ud ha alcanzado el monto de recarga permitido…»" to "Ya recargaste el máximo que ETECSA deja en ese periodo. El mismo mensaje dice desde qué día puedes volver a recargar; ARVIKO lo muestra en Inicio y te puede avisar ese día (Más → Alertas y permisos, «Día de recarga»).",
)

@Composable
fun AyudaSinInternet(lista: List<Pair<String, String>> = PREGUNTAS) {
    Column {
        lista.forEachIndexed { i, (pregunta, respuesta) ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            var abierta by rememberSaveable(pregunta) { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().animateContentSize()
                .toggleable(abierta, role = Role.Button) { abierta = it }
                .semantics { stateDescription = if (abierta) "Abierta" else "Cerrada" }
                .heightIn(min = 48.dp).padding(vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pregunta, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Icon(Iconos.Flecha, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp).rotate(if (abierta) 90f else 0f))
                }
                if (abierta) Text(respuesta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
