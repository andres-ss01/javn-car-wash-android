package com.javn.carwash.ui.admin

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
import com.javn.carwash.domain.model.PAYMENT_STATES
import com.javn.carwash.domain.model.Payment
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusTag
import com.javn.carwash.ui.worker.DetailRow
import com.javn.carwash.ui.worker.MessageBanner
import com.javn.carwash.ui.worker.WorkerGate

/** Fase 9: pagos (admin/pagos.js): ver, marcar pagado, rechazar y reembolsar. */
@Composable
fun AdminPaymentsScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminPaymentsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isAdmin = user?.rol == Role.ADMINISTRADOR

    LaunchedEffect(user?.id, isAdmin) {
        if (isAdmin) viewModel.load() else viewModel.reset()
    }

    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return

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
                    Text("Pagos", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Los pagos se registran desde Órdenes ▸ Cobrar",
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
                FilterChip(selected = state.statusFilter == null, onClick = { viewModel.onStatusFilter(null) }, label = { Text("Todos") })
                PAYMENT_STATES.forEach { key ->
                    FilterChip(
                        selected = state.statusFilter == key,
                        onClick = { viewModel.onStatusFilter(key) },
                        label = { Text(key.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }

        state.notice?.let { item { MessageBanner(it, isError = false, onDismiss = viewModel::dismissMessages) } }
        state.actionError?.let { item { MessageBanner(it, isError = true, onDismiss = viewModel::dismissMessages) } }

        when {
            state.isLoading && state.payments.isEmpty() -> item { LoadingBox() }

            state.error != null && state.payments.isEmpty() -> item {
                ErrorMessage("No se pudieron cargar los pagos: ${state.error}", onRetry = viewModel::load)
            }

            state.payments.isEmpty() -> item { EmptyState(title = "Sin pagos", message = "Aún no hay pagos registrados.") }

            else -> {
                state.error?.let { m -> item { ErrorMessage("No se pudo actualizar: $m", onRetry = viewModel::load) } }
                if (state.visible.isEmpty()) {
                    item {
                        Text(
                            text = "Ningún pago con ese estado.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    items(state.visible, key = { it.id }) { payment ->
                        PaymentCard(
                            payment = payment,
                            busy = state.busyId == payment.id,
                            anyBusy = state.busyId != null,
                            onPaid = { viewModel.markPaid(payment) },
                            onReject = { viewModel.reject(payment) },
                            onRefund = { viewModel.askRefund(payment) },
                        )
                    }
                }
            }
        }
    }

    state.refundTarget?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRefund,
            title = { Text("Reembolsar pago") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("¿Reembolsar el pago #${target.id}${target.monto?.let { " de ${it.toMoney()}" }.orEmpty()}?")
                    state.refundError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRefund, enabled = !state.refunding) {
                    Text(if (state.refunding) "Procesando…" else "Reembolsar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissRefund, enabled = !state.refunding) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PaymentCard(
    payment: Payment,
    busy: Boolean,
    anyBusy: Boolean,
    onPaid: () -> Unit,
    onReject: () -> Unit,
    onRefund: () -> Unit,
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
                    text = "Pago #${payment.id}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                StatusTag(text = payment.estadoLegible, color = statusColor(payment))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DetailRow("Orden", payment.idOrden?.let { "#$it" } ?: "—")
            DetailRow("Monto", payment.monto?.toMoney() ?: "—")
            DetailRow("Método", payment.metodo.replaceFirstChar { it.uppercase() })
            DetailRow("Fecha", payment.fecha.toDateTimeDisplay())
            payment.referencia?.let { DetailRow("Referencia", it) }

            when (payment.estadoClave) {
                "pendiente" -> Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Marcar pagado", onPaid, loading = busy, enabled = !anyBusy)
                    SecondaryButton("Rechazar", onReject, enabled = !anyBusy)
                }
                "pagado" -> SecondaryButton("Reembolsar", onRefund, enabled = !anyBusy, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun statusColor(payment: Payment): Color = when (payment.estadoClave) {
    "pagado" -> MaterialTheme.colorScheme.primary
    "rechazado" -> MaterialTheme.colorScheme.error
    "pendiente" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
