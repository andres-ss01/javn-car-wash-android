package com.javn.carwash.ui.tracking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.javn.carwash.core.toDateTimeDisplay
import com.javn.carwash.domain.model.OrderTracking
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.StatusTag

/** Fase 6: seguimiento de las órdenes del cliente, con refresco automático (pages/seguimiento.html). */
@Composable
fun TrackingScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrackingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Carga al tener sesión; si el usuario cambia (o cierra sesión) se descarta lo anterior.
    LaunchedEffect(user?.id, user == null) {
        if (user == null) viewModel.reset() else viewModel.load()
    }

    // Refresca cada 10 s solo mientras la pantalla está visible y la orden sigue abierta.
    val selectedId = state.selectedOrderId
    LaunchedEffect(selectedId, user == null, state.retry) {
        if (user != null && selectedId != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.pollTracking(selectedId) }
        }
    }

    if (user == null) {
        EmptyState(
            modifier = modifier,
            title = "Inicia sesión",
            message = "Entra a tu cuenta para seguir el avance de tu vehículo.",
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
                Text("Seguimiento de vehículo", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Se actualiza solo cada 10 segundos",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JavnTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    label = "Número de orden, cita o matrícula",
                    error = state.searchError,
                    imeAction = ImeAction.Done,
                    onImeAction = viewModel::search,
                )
                PrimaryButton(text = "Buscar", onClick = viewModel::search)
            }
        }

        if (state.orders.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.orders.forEach { order ->
                        FilterChip(
                            selected = order.id == state.selectedOrderId,
                            onClick = { viewModel.select(order.id) },
                            label = { Text(order.etiqueta) },
                        )
                    }
                }
            }
        }

        when {
            state.isLoading && state.selectedOrderId == null -> item { LoadingBox() }

            state.error != null && state.selectedOrderId == null -> item {
                ErrorMessage(
                    message = "No se pudieron cargar tus órdenes: ${state.error}",
                    onRetry = viewModel::load,
                )
            }

            state.selectedOrderId == null -> item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    EmptyState(
                        title = "No hay órdenes activas todavía",
                        message = "Cuando tu cita pase a servicio podrás seguir su avance aquí.",
                    )
                }
            }

            else -> item {
                TrackingDetail(
                    tracking = state.tracking,
                    error = state.trackingError,
                    onRetry = viewModel::refresh,
                )
            }
        }
    }
}

@Composable
private fun TrackingDetail(
    tracking: OrderTracking?,
    error: String?,
    onRetry: () -> Unit,
) {
    when {
        tracking != null -> TrackingCard(tracking = tracking, refreshError = error)

        error != null -> ErrorMessage(
            message = "No se pudo cargar el seguimiento: $error",
            onRetry = onRetry,
        )

        else -> LoadingBox()
    }
}

@Composable
private fun TrackingCard(tracking: OrderTracking, refreshError: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Encabezado centrado: número de orden y vehículo
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Orden #${tracking.id}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (tracking.vehiculo.isNotBlank()) {
                    Text(
                        text = tracking.vehiculo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            StepTracker(steps = tracking.pasos, current = tracking.paso)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoRow("Estado") { StatusTag(text = tracking.estadoActual) }
                InfoText("Inicio", tracking.fechaInicio.toDateTimeDisplay())
                if (!tracking.finalizada) InfoText("Entrega estimada", tracking.entregaEstimada.toDateTimeDisplay())
                InfoText("Trabajador", tracking.trabajadores.joinToString(", ").ifBlank { "Por asignar" })
            }

            if (tracking.historial.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("Historial", style = MaterialTheme.typography.titleMedium)
                tracking.historial.forEach { event ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(event.estado, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = event.fecha.toDateTimeDisplay(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Un refresco automático falló, pero se sigue mostrando el último avance conocido.
            refreshError?.let {
                Text(
                    text = "No se pudo actualizar: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** Verde de los pasos ya completados (como en la web). */
private val StepDone = Color(0xFF4ADE80)

/**
 * Avance con un círculo por estado unidos por una línea: los pasos completados en verde con ✓,
 * el actual resaltado con su número y los siguientes en gris. Debajo de cada círculo, su nombre.
 */
@Composable
private fun StepTracker(steps: List<String>, current: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Paso $current de ${steps.size}: ${steps.getOrNull(current - 1).orEmpty()}" },
    ) {
        steps.forEachIndexed { index, name ->
            val step = index + 1
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Línea hacia el paso anterior (mitad izquierda) y hacia el siguiente (mitad derecha)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(
                                    when {
                                        index == 0 -> Color.Transparent
                                        step <= current -> StepDone
                                        else -> colors.outline
                                    },
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(
                                    when {
                                        index == steps.lastIndex -> Color.Transparent
                                        step < current -> StepDone
                                        else -> colors.outline
                                    },
                                ),
                        )
                    }
                    StepDot(step = step, done = step < current, current = step == current)
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = if (step <= current) colors.onSurface else colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun StepDot(step: Int, done: Boolean, current: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                when {
                    done -> StepDone
                    current -> colors.primary
                    else -> colors.surfaceVariant
                },
            )
            .border(2.dp, if (done || current) Color.Transparent else colors.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF0B0F17), modifier = Modifier.size(20.dp))
        } else {
            Text(
                text = step.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (current) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

/** "Estado:" en negritas y el valor a su lado, alineado a la izquierda (como en la web). */
@Composable
private fun InfoRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label:", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun InfoText(label: String, value: String) {
    InfoRow(label) {
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
