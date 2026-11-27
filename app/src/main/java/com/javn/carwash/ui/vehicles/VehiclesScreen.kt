package com.javn.carwash.ui.vehicles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.User
import com.javn.carwash.domain.model.Vehicle
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton

/** Fase 3: lista de vehículos del cliente con alta, edición y baja. */
@Composable
fun VehiclesScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    onBook: (vehicleId: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VehiclesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Carga al tener sesión; si el usuario cambia (o cierra sesión) se descarta lo anterior.
    LaunchedEffect(user?.id, user == null) {
        if (user == null) viewModel.reset() else viewModel.load()
    }

    if (user == null) {
        EmptyState(
            modifier = modifier,
            title = "Inicia sesión",
            message = "Entra a tu cuenta para ver y administrar tus vehículos.",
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
                Text("Mis vehículos", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Los vehículos que registres aparecerán al reservar una cita",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when {
            state.isLoading && state.vehicles.isEmpty() -> item { LoadingBox() }

            state.error != null && state.vehicles.isEmpty() -> item {
                ErrorMessage(
                    message = "No se pudieron cargar tus vehículos: ${state.error}",
                    onRetry = viewModel::load,
                )
            }

            state.vehicles.isEmpty() -> item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    EmptyState(
                        title = "Aún no tienes vehículos",
                        message = "Agrega tu primer vehículo para poder agendar una cita.",
                        actionLabel = "Agregar vehículo",
                        onAction = viewModel::openCreate,
                    )
                }
            }

            else -> {
                item { PrimaryButton(text = "Agregar vehículo", onClick = viewModel::openCreate) }
                items(state.vehicles, key = { it.id }) { vehicle ->
                    VehicleCard(
                        vehicle = vehicle,
                        onBook = { onBook(vehicle.id) },
                        onEdit = { viewModel.openEdit(vehicle) },
                        onDelete = { viewModel.askDelete(vehicle) },
                    )
                }
            }
        }
    }

    state.form?.let { form ->
        VehicleFormDialog(
            form = form,
            types = state.types,
            onChange = viewModel::onFormChange,
            onSubmit = viewModel::submitForm,
            onDismiss = viewModel::dismissForm,
        )
    }

    state.deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!state.deleting) viewModel.dismissDelete() },
            title = { Text("Eliminar vehículo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "¿Eliminar ${target.titulo} (${target.matricula})? " +
                            "Si el vehículo tiene citas, el servidor no permitirá borrarlo.",
                    )
                    state.deleteError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete, enabled = !state.deleting) {
                    Text(
                        text = if (state.deleting) "Eliminando…" else "Eliminar",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDelete, enabled = !state.deleting) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle,
    onBook: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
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
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = vehicle.titulo.ifBlank { "Vehículo" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = vehicle.tipo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.padding(start = 8.dp),
                ) {
                    Text(
                        text = vehicle.matricula.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DetailRow("Color", vehicle.color ?: "—")
            DetailRow("Año", vehicle.anio?.toString() ?: "—")

            PrimaryButton(text = "Agendar cita", onClick = onBook, modifier = Modifier.padding(top = 6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryButton(text = "Editar", onClick = onEdit, modifier = Modifier.weight(1f))
                SecondaryButton(text = "Eliminar", onClick = onDelete, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
