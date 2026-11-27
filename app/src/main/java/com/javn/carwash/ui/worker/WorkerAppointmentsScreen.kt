package com.javn.carwash.ui.worker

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
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusTag

/** Fase 8: citas para el trabajador — confirmar, recibir vehículo, no asistió y cancelar (admin/citas.js). */
@Composable
fun WorkerAppointmentsScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkerAppointmentsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWorker = user?.rol in STAFF_ROLES

    LaunchedEffect(user?.id, isWorker) {
        if (isWorker) viewModel.load() else viewModel.reset()
    }

    if (!WorkerGate(user, onGoToLogin, modifier, allowed = STAFF_ROLES)) return

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Citas", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Confirma y recibe los vehículos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = viewModel::load, enabled = !state.isLoading) { Text("Actualizar") }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.statusFilter == null,
                    onClick = { viewModel.onStatusFilter(null) },
                    label = { Text("Todas") },
                )
                APPOINTMENT_FILTERS.forEach { key ->
                    FilterChip(
                        selected = state.statusFilter == key,
                        onClick = { viewModel.onStatusFilter(key) },
                        label = { Text(key.replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }

        state.notice?.let { item { MessageBanner(it, isError = false, onDismiss = viewModel::dismissMessages) } }
        state.actionError?.let { item { MessageBanner(it, isError = true, onDismiss = viewModel::dismissMessages) } }

        when {
            state.isLoading && state.appointments.isEmpty() -> item { LoadingBox() }

            state.error != null && state.appointments.isEmpty() -> item {
                ErrorMessage(message = "No se pudieron cargar las citas: ${state.error}", onRetry = viewModel::load)
            }

            state.appointments.isEmpty() -> item {
                EmptyState(title = "Sin citas", message = "Cuando haya citas agendadas aparecerán aquí.")
            }

            else -> {
                state.error?.let { message ->
                    item { ErrorMessage(message = "No se pudo actualizar: $message", onRetry = viewModel::load) }
                }
                if (state.visible.isEmpty()) {
                    item {
                        Text(
                            text = "Ninguna cita con ese estado.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    items(state.visible, key = { it.id }) { appointment ->
                        WorkerAppointmentCard(
                            appointment = appointment,
                            busy = state.busyId == appointment.id,
                            anyBusy = state.busyId != null,
                            onConfirm = { viewModel.confirm(appointment) },
                            onReceive = { viewModel.receiveVehicle(appointment) },
                            onNoShow = { viewModel.noShow(appointment) },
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
private fun WorkerAppointmentCard(
    appointment: Appointment,
    busy: Boolean,
    anyBusy: Boolean,
    onConfirm: () -> Unit,
    onReceive: () -> Unit,
    onNoShow: () -> Unit,
    onCancel: () -> Unit,
) {
    // Mismas reglas que la web: confirmar solo si está programada; el resto, si está programada o confirmada.
    val isScheduled = appointment.estadoClave == "programada"
    val isOpen = appointment.puedeCancelarse

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            DetailRow("Inicio", appointment.fechaHoraInicio.toDateTimeDisplay())
            DetailRow("Vehículo", appointment.vehiculo)
            appointment.cliente?.let { DetailRow("Cliente", it) }
            if (appointment.servicios.isNotEmpty()) DetailRow("Servicios", appointment.servicios.joinToString(", "))
            DetailRow("Total", appointment.total?.toMoney() ?: "—")

            if (isOpen) {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isScheduled) {
                        SecondaryButton(text = "Confirmar", onClick = onConfirm, enabled = !anyBusy, modifier = Modifier.fillMaxWidth())
                    }
                    PrimaryButton(text = "Recibir vehículo", onClick = onReceive, loading = busy, enabled = !anyBusy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(text = "No asistió", onClick = onNoShow, enabled = !anyBusy, modifier = Modifier.weight(1f))
                        SecondaryButton(text = "Cancelar", onClick = onCancel, enabled = !anyBusy, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun statusColor(appointment: Appointment): Color = when (appointment.estadoClave) {
    "cancelada", "no_asistio" -> MaterialTheme.colorScheme.error
    "programada" -> MaterialTheme.colorScheme.tertiary
    "confirmada", "completada", "finalizada", "en_curso" -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
