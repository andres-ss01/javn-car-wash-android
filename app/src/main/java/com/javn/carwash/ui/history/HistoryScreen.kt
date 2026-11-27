package com.javn.carwash.ui.history

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toDateTimeDisplay
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.Appointment
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusTag

/** Fase 5: historial de citas con buscador, filtro por estado, recibo y cancelación (pages/historial.html). */
@Composable
fun HistoryScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    onBook: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Carga al tener sesión; si el usuario cambia (o cierra sesión) se descarta lo anterior.
    LaunchedEffect(user?.id, user == null) {
        if (user == null) viewModel.reset() else viewModel.load()
    }

    if (user == null) {
        EmptyState(
            modifier = modifier,
            title = "Inicia sesión",
            message = "Entra a tu cuenta para ver tu historial de citas.",
            actionLabel = "Iniciar sesión",
            onAction = onGoToLogin,
        )
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Historial de servicios", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Tus citas y su estado",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.appointments.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JavnTextField(
                        value = state.query,
                        onValueChange = viewModel::onQueryChange,
                        label = "Vehículo / matrícula",
                        imeAction = ImeAction.Done,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.statusFilter == null,
                            onClick = { viewModel.onStatusFilter(null) },
                            label = { Text("Todas") },
                        )
                        state.statuses.forEach { (key, text) ->
                            FilterChip(
                                selected = state.statusFilter == key,
                                onClick = { viewModel.onStatusFilter(key) },
                                label = { Text(text) },
                            )
                        }
                    }
                }
            }
        }

        when {
            state.isLoading && state.appointments.isEmpty() -> item { LoadingBox() }

            state.error != null && state.appointments.isEmpty() -> item {
                ErrorMessage(
                    message = "No se pudo cargar tu historial: ${state.error}",
                    onRetry = viewModel::load,
                )
            }

            state.appointments.isEmpty() -> item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    EmptyState(
                        title = "Aún no tienes citas",
                        message = "Cuando agendes un servicio aparecerá aquí con su estado.",
                        actionLabel = "Reservar cita",
                        onAction = onBook,
                    )
                }
            }

            else -> {
                // Si falló una actualización pero ya había citas, se muestran y se avisa.
                state.error?.let { message ->
                    item { ErrorMessage(message = "No se pudo actualizar: $message", onRetry = viewModel::load) }
                }
                if (state.visible.isEmpty()) {
                    item {
                        Text(
                            text = "Ninguna cita coincide con la búsqueda.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    items(state.visible, key = { it.id }) { appointment ->
                        AppointmentCard(
                            appointment = appointment,
                            onShareReceipt = { shareReceipt(context, appointment) },
                            onCancel = { viewModel.askCancel(appointment) },
                        )
                    }
                }
            }
        }
    }

    state.cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!state.cancelling) viewModel.dismissCancel() },
            title = { Text("Cancelar cita") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("¿Cancelar la cita #${target.id} de ${target.vehiculo}?")
                    state.cancelError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmCancel, enabled = !state.cancelling) {
                    Text(
                        text = if (state.cancelling) "Cancelando…" else "Cancelar cita",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCancel, enabled = !state.cancelling) { Text("Conservar") }
            },
        )
    }
}

@Composable
private fun AppointmentCard(
    appointment: Appointment,
    onShareReceipt: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Cita #${appointment.id}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                StatusTag(text = appointment.estadoLegible, color = statusColor(appointment))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DetailRow("Fecha", appointment.fechaHoraInicio.toDateTimeDisplay())
            DetailRow("Vehículo", appointment.vehiculo)
            if (appointment.servicios.isNotEmpty()) {
                DetailRow("Servicios", appointment.servicios.joinToString(", "))
            }
            DetailRow("Total", appointment.total?.toMoney() ?: "—")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryButton(text = "Compartir recibo", onClick = onShareReceipt, modifier = Modifier.weight(1f))
                if (appointment.puedeCancelarse) {
                    SecondaryButton(text = "Cancelar", onClick = onCancel, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun statusColor(appointment: Appointment): Color = when (appointment.estadoClave) {
    "cancelada", "no_asistio" -> MaterialTheme.colorScheme.error
    "programada" -> MaterialTheme.colorScheme.tertiary
    "confirmada", "completada", "finalizada" -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun DetailRow(label: String, value: String) {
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

/** Equivale al "Recibo" de la web (que abre una ventana para imprimir): aquí se comparte como texto. */
private fun shareReceipt(context: Context, appointment: Appointment) {
    val receipt = buildString {
        appendLine("JAVN Car Wash")
        appendLine("Recibo de cita #${appointment.id}")
        appendLine()
        appendLine("Fecha: ${appointment.fechaHoraInicio.toDateTimeDisplay()}")
        appendLine("Vehículo: ${appointment.vehiculo}")
        if (appointment.servicios.isNotEmpty()) appendLine("Servicios: ${appointment.servicios.joinToString(", ")}")
        appendLine("Estado: ${appointment.estadoLegible}")
        append("Total: ${appointment.total?.toMoney() ?: "—"}")
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Recibo de cita #${appointment.id}")
        putExtra(Intent.EXTRA_TEXT, receipt)
    }
    context.startActivity(Intent.createChooser(send, "Compartir recibo"))
}
