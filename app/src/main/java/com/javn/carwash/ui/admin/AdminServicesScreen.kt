package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.AdminServiceItem
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.theme.TextMuted
import com.javn.carwash.ui.worker.MessageBanner
import com.javn.carwash.ui.worker.WorkerGate

/** Administrador: servicios del catálogo con sus precios por tipo de vehículo. */
@Composable
fun AdminServicesScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminServicesViewModel = hiltViewModel(),
) {
    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver al panel") }
        Text("Servicios y precios", style = MaterialTheme.typography.headlineMedium)
        PrimaryButton("+ Nuevo servicio", viewModel::openCreate, Modifier.fillMaxWidth())
        state.notice?.let { MessageBanner(it, isError = false, onDismiss = viewModel::dismissNotice) }

        when {
            state.isLoading -> LoadingBox()
            state.error != null && state.items.isEmpty() -> ErrorMessage(state.error.orEmpty(), onRetry = viewModel::load)
            else -> state.items.forEach { item -> ServiceAdminCard(item) { viewModel.openEdit(item) } }
        }
        Text(
            "Los cambios de precio aplican a las citas nuevas; las ya agendadas conservan su precio.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
    }

    state.form?.let { ServiceFormDialog(it, state, viewModel) }
}

@Composable
private fun ServiceAdminCard(item: AdminServiceItem, onEdit: () -> Unit) {
    val s = item.service
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.nombre, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (!item.activo) Text("Oculto", color = Bad, style = MaterialTheme.typography.labelMedium)
            }
            Text(s.descripcion, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Text("${s.duracionMin} min", style = MaterialTheme.typography.bodySmall)
            s.precios.forEach { p ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(p.tipo, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(p.precio.toMoney(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            TextButton(onClick = onEdit, modifier = Modifier.align(Alignment.End)) { Text("Editar") }
        }
    }
}

@Composable
private fun ServiceFormDialog(form: ServiceForm, state: AdminServicesUiState, viewModel: AdminServicesViewModel) {
    val busy = form.submitting
    AlertDialog(
        onDismissRequest = viewModel::dismissForm,
        title = { Text(if (form.isEditing) "Editar servicio" else "Nuevo servicio") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                JavnTextField(form.nombre, viewModel::onNombre, "Nombre", error = form.errors["nombre"], enabled = !busy)
                JavnTextField(
                    form.descripcion, viewModel::onDescripcion, "Descripción",
                    error = form.errors["descripcion"], enabled = !busy, singleLine = false,
                )
                JavnTextField(
                    form.duracion, viewModel::onDuracion, "Duración (minutos)",
                    error = form.errors["duracion"], keyboardType = KeyboardType.Number, enabled = !busy,
                )
                Text("Precio por tipo de vehículo", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                state.types.forEach { type ->
                    JavnTextField(
                        form.prices[type.id].orEmpty(), { viewModel.onPrice(type.id, it) }, "${type.nombre} ($)",
                        error = form.errors["precio${type.id}"], keyboardType = KeyboardType.Decimal, enabled = !busy,
                    )
                }
                Text(
                    "Deja vacío el tipo de vehículo que no aplique.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                form.errors["precios"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Visible para los clientes", modifier = Modifier.weight(1f))
                    Switch(checked = form.activo, onCheckedChange = viewModel::onActivo, enabled = !busy)
                }
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::submit, enabled = !busy) {
                Text(if (busy) "Guardando…" else if (form.isEditing) "Guardar" else "Agregar")
            }
        },
        dismissButton = { TextButton(onClick = viewModel::dismissForm, enabled = !busy) { Text("Cancelar") } },
    )
}
