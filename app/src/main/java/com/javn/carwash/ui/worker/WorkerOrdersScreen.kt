package com.javn.carwash.ui.worker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.PAYMENT_METHODS
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.domain.model.WorkerOrder
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnDropdown
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusTag

/** Fase 8: órdenes abiertas del trabajador — avanzar estado y cobrar (trabajador/ordenes.html). */
@Composable
fun WorkerOrdersScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkerOrdersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWorker = user?.rol in STAFF_ROLES
    val canAssign = user?.rol == Role.ADMINISTRADOR

    // Carga al entrar como trabajador; si cambia el usuario o cierra sesión se descarta lo anterior.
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
                    Text("Órdenes", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Avanza el estado y el cliente recibe una notificación",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = viewModel::load, enabled = !state.isLoading) { Text("Actualizar") }
            }
        }

        state.notice?.let { item { MessageBanner(it, isError = false, onDismiss = viewModel::dismissMessages) } }
        state.actionError?.let { item { MessageBanner(it, isError = true, onDismiss = viewModel::dismissMessages) } }

        when {
            state.isLoading && state.orders.isEmpty() -> item { LoadingBox() }

            state.error != null && state.orders.isEmpty() -> item {
                ErrorMessage(message = "No se pudieron cargar las órdenes: ${state.error}", onRetry = viewModel::load)
            }

            state.orders.isEmpty() -> item {
                EmptyState(
                    title = "Sin órdenes abiertas",
                    message = "Recibe un vehículo desde la pestaña Citas para crear una orden.",
                )
            }

            else -> {
                state.error?.let { message ->
                    item { ErrorMessage(message = "No se pudo actualizar: $message", onRetry = viewModel::load) }
                }
                items(state.orders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        busy = state.busyId == order.id,
                        anyBusy = state.busyId != null,
                        onAdvance = { viewModel.advanceOrCharge(order) },
                        onCharge = { viewModel.openPayment(order) },
                        onAssign = if (canAssign) ({ viewModel.openAssign(order) }) else null,
                    )
                }
            }
        }
    }

    state.paymentTarget?.let { target ->
        PaymentDialog(order = target, state = state, viewModel = viewModel)
    }

    state.assignTarget?.let { target ->
        AssignDialog(order = target, state = state, viewModel = viewModel)
    }
}

@Composable
private fun OrderCard(
    order: WorkerOrder,
    busy: Boolean,
    anyBusy: Boolean,
    onAdvance: () -> Unit,
    onCharge: () -> Unit,
    onAssign: (() -> Unit)?,
) {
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
                    text = "Orden #${order.id}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                StatusTag(text = order.estado)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DetailRow("Vehículo", order.vehiculo)
            order.cliente?.let { DetailRow("Cliente", it) }
            order.idCita?.let { DetailRow("Cita", "#$it") }
            DetailRow("Total", order.total?.toMoney() ?: "—")
            DetailRow("Saldo", order.saldo?.toMoney() ?: "—")
            DetailRow("Trabajadores", order.trabajadores ?: "—")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrimaryButton(
                    // En el último paso no se termina sin cobrar: primero se registra el pago
                    text = when {
                        order.nextIsLast && order.hasBalance -> "Cobrar y terminar"
                        order.nextIsLast -> "Terminar"
                        else -> "Avanzar"
                    },
                    onClick = onAdvance,
                    loading = busy,
                    enabled = !anyBusy,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(text = "Cobrar", onClick = onCharge, modifier = Modifier.weight(1f))
            }
            if (onAssign != null) {
                SecondaryButton(text = "Asignar trabajador", onClick = onAssign, enabled = !anyBusy)
            }
        }
    }
}

/** Registrar pago. Nunca se pide el número completo de tarjeta ni el CVV: solo últimos 4, marca y referencia. */
@Composable
private fun PaymentDialog(order: WorkerOrder, state: WorkerOrdersUiState, viewModel: WorkerOrdersViewModel) {
    val form = state.form
    AlertDialog(
        onDismissRequest = viewModel::dismissPayment,
        title = {
            Text(
                if (state.finishAfterPayment) "Cobrar y terminar · Orden #${order.id}" else "Registrar pago · Orden #${order.id}",
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JavnTextField(
                    value = form.monto,
                    onValueChange = viewModel::onMonto,
                    label = "Monto",
                    error = form.montoError,
                    keyboardType = KeyboardType.Decimal,
                    enabled = !form.submitting,
                    imeAction = ImeAction.Done,
                )
                JavnDropdown(
                    label = "Método",
                    options = PAYMENT_METHODS,
                    selected = form.metodo,
                    optionLabel = { it.replaceFirstChar { c -> c.uppercase() } },
                    onSelected = viewModel::onMetodo,
                )
                if (form.metodo != "efectivo") {
                    JavnTextField(
                        value = form.referencia,
                        onValueChange = viewModel::onReferencia,
                        label = "Referencia de la pasarela",
                        error = form.referenciaError,
                        enabled = !form.submitting,
                    )
                }
                if (form.metodo == "tarjeta") {
                    JavnTextField(
                        value = form.ultimos4,
                        onValueChange = viewModel::onUltimos4,
                        label = "Últimos 4 dígitos (opcional)",
                        error = form.ultimos4Error,
                        keyboardType = KeyboardType.Number,
                        enabled = !form.submitting,
                    )
                    JavnTextField(
                        value = form.marca,
                        onValueChange = viewModel::onMarca,
                        label = "Marca de tarjeta (opcional)",
                        enabled = !form.submitting,
                        imeAction = ImeAction.Done,
                    )
                }
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::submitPayment, enabled = !form.submitting) {
                Text(if (form.submitting) "Registrando…" else "Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissPayment, enabled = !form.submitting) { Text("Cancelar") }
        },
    )
}

/** Administrador: elige a qué trabajador activo se asigna la orden (POST /api/ordenes/{id}/trabajadores). */
@Composable
private fun AssignDialog(order: WorkerOrder, state: WorkerOrdersUiState, viewModel: WorkerOrdersViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::dismissAssign,
        title = { Text("Asignar trabajador · Orden #${order.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    state.loadingWorkers -> LoadingBox()
                    state.workers.isEmpty() -> Text(
                        text = "No hay trabajadores activos.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> JavnDropdown(
                        label = "Trabajador",
                        options = state.workers,
                        selected = state.workers.firstOrNull { it.id == state.selectedWorkerId },
                        optionLabel = { it.nombreCompleto },
                        onSelected = { viewModel.selectWorker(it.id) },
                    )
                }
                state.assignError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::confirmAssign, enabled = !state.assigning && !state.loadingWorkers && state.workers.isNotEmpty()) {
                Text(if (state.assigning) "Asignando…" else "Asignar")
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissAssign, enabled = !state.assigning) { Text("Cancelar") }
        },
    )
}
