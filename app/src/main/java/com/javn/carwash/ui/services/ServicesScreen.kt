package com.javn.carwash.ui.services

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.ServiceCard

/** Catálogo completo con precios por tipo de vehículo (equivale a pages/servicios.html). */
@Composable
fun ServicesScreen(
    onReserve: (serviceId: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ServicesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Servicios", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Elige el cuidado ideal para tu vehículo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when {
            state.isLoading -> item { LoadingBox() }

            state.error != null -> item {
                ErrorMessage(
                    message = "No se pudo cargar el catálogo: ${state.error}",
                    onRetry = { viewModel.load(forceRefresh = true) },
                )
            }

            state.services.isEmpty() -> item {
                Text("Sin servicios disponibles.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            else -> items(state.services, key = { it.id }) { service ->
                ServiceCard(
                    service = service,
                    actionLabel = "Reservar",
                    onAction = { onReserve(service.id) },
                )
            }
        }
    }
}
