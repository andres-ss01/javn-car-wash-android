package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.WORK_SHIFTS
import com.javn.carwash.domain.model.WorkerInfo
import com.javn.carwash.domain.model.shiftLabel
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnDropdown
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.theme.TextMuted
import com.javn.carwash.ui.worker.MessageBanner

/** Equipo ▸ Trabajadores: lista, alta con todos sus datos, edición, pago por día y activar / desactivar. */
@Composable
fun AdminWorkersScreen(
    modifier: Modifier = Modifier,
    viewModel: AdminWorkersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PrimaryButton("+ Nuevo trabajador", viewModel::openCreate, Modifier.fillMaxWidth())
        state.notice?.let { MessageBanner(it, isError = false, onDismiss = viewModel::dismissMessages) }
        state.actionError?.let { MessageBanner(it, isError = true, onDismiss = viewModel::dismissMessages) }

        when {
            state.isLoading -> LoadingBox()
            state.error != null && state.workers.isEmpty() -> ErrorMessage(state.error.orEmpty(), onRetry = viewModel::load)
            state.workers.isEmpty() -> EmptyState(
                title = "Sin trabajadores",
                message = "Da de alta a tu primer lavador con el botón de arriba.",
            )
            else -> state.workers.forEach { w ->
                WorkerCard(
                    worker = w,
                    busy = state.busyId == w.id,
                    onEdit = { viewModel.openEdit(w) },
                    onToggle = { viewModel.toggleActive(w) },
                )
            }
        }
    }

    state.form?.let { WorkerFormDialog(it, viewModel) }
}

@Composable
private fun WorkerCard(worker: WorkerInfo, busy: Boolean, onEdit: () -> Unit, onToggle: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    worker.nombreCompleto,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!worker.activo) Text("Inactivo", color = Bad, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                "Turno: ${shiftLabel(worker.turno).ifBlank { "—" }} · Pago por día: ${worker.pagoDia?.toMoney() ?: "sin definir"}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                listOfNotNull(worker.telefono, worker.correo.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onEdit, enabled = !busy) { Text("Editar") }
                TextButton(onClick = onToggle, enabled = !busy) {
                    Text(if (busy) "…" else if (worker.activo) "Desactivar" else "Activar", color = if (worker.activo) Bad else MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun WorkerFormDialog(form: WorkerForm, viewModel: AdminWorkersViewModel) {
    val busy = form.submitting
    AlertDialog(
        onDismissRequest = viewModel::dismissForm,
        title = { Text(if (form.isEditing) "Editar trabajador" else "Nuevo trabajador") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Datos personales", style = MaterialTheme.typography.titleSmall)
                JavnTextField(form.nombre, viewModel::onNombre, "Nombre", error = form.errors[WorkerField.NOMBRE], enabled = !busy)
                JavnTextField(form.apellidos, viewModel::onApellidos, "Apellidos", error = form.errors[WorkerField.APELLIDOS], enabled = !busy)
                JavnTextField(
                    form.telefono, viewModel::onTelefono, "Teléfono (10 dígitos)",
                    error = form.errors[WorkerField.TELEFONO], keyboardType = KeyboardType.Phone, enabled = !busy,
                )
                if (!form.isEditing) {
                    Text("Cuenta para entrar a la app", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    JavnTextField(
                        form.correo, viewModel::onCorreo, "Correo",
                        error = form.errors[WorkerField.CORREO], keyboardType = KeyboardType.Email, enabled = !busy,
                    )
                    JavnTextField(
                        form.contrasena, viewModel::onContrasena, "Contraseña (mín. 8)",
                        error = form.errors[WorkerField.CONTRASENA], hideText = true,
                        keyboardType = KeyboardType.Password, enabled = !busy,
                    )
                }
                Text("Datos laborales", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                JavnTextField(form.rfc, viewModel::onRfc, "RFC", error = form.errors[WorkerField.RFC], enabled = !busy)
                JavnTextField(form.curp, viewModel::onCurp, "CURP", error = form.errors[WorkerField.CURP], enabled = !busy)
                JavnDropdown(
                    label = "Turno", options = WORK_SHIFTS, selected = form.turno,
                    optionLabel = { shiftLabel(it) }, onSelected = viewModel::onTurno,
                )
                JavnTextField(
                    form.pagoDia, viewModel::onPago, "Pago por día ($)",
                    error = form.errors[WorkerField.PAGO], keyboardType = KeyboardType.Decimal,
                    enabled = !busy, imeAction = ImeAction.Done,
                )
                Text(
                    "Se paga completo cada día trabajado y la mitad si acepta descansar por sugerencia del sistema.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::submit, enabled = !busy) {
                Text(if (busy) "Guardando…" else if (form.isEditing) "Guardar" else "Dar de alta")
            }
        },
        dismissButton = { TextButton(onClick = viewModel::dismissForm, enabled = !busy) { Text("Cancelar") } },
    )
}
