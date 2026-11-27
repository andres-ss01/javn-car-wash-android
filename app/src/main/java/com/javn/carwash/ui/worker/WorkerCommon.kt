package com.javn.carwash.ui.worker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.EmptyState

/** Roles del personal: trabajador y (Fase 9) administrador. */
val STAFF_ROLES = setOf(Role.TRABAJADOR, Role.ADMINISTRADOR)

/** Sin sesión o sin un rol permitido: muestra el aviso y devuelve false (la pantalla no debe seguir). */
@Composable
fun WorkerGate(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    allowed: Set<Role> = setOf(Role.TRABAJADOR),
): Boolean {
    if (user == null) {
        EmptyState(
            modifier = modifier,
            title = "Inicia sesión",
            message = "Entra con tu cuenta de trabajador para ver el panel.",
            actionLabel = "Iniciar sesión",
            onAction = onGoToLogin,
        )
        return false
    }
    if (user.rol !in allowed) {
        EmptyState(
            modifier = modifier,
            title = "Solo para personal",
            message = "Esta sección es para cuentas del personal.",
        )
        return false
    }
    return true
}

/** Aviso de éxito (menta) o de error (rojo) con botón para cerrarlo. */
@Composable
fun MessageBanner(text: String, isError: Boolean, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )
        TextButton(onClick = onDismiss) { Text("Cerrar") }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp),
        )
    }
}
