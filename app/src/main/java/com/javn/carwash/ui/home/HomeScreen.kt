package com.javn.carwash.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.ServiceCard

/** Pantalla de inicio (equivale a index.html): hero, servicios destacados y llamada a registrarse. */
@Composable
fun HomeScreen(
    user: User?,
    onSeeServices: () -> Unit,
    onReserve: (serviceId: Int?) -> Unit,
    onGoToRegister: () -> Unit,
    onGoToLogin: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Hero(user, onReserve = { onReserve(null) }, onSeeServices = onSeeServices) }

        item {
            Text(
                text = "Nuestros servicios",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        when {
            state.isLoading -> item { LoadingBox() }

            state.error != null -> item {
                ErrorMessage(
                    message = "No se pudo cargar el catálogo: ${state.error}",
                    onRetry = viewModel::load,
                )
            }

            state.services.isEmpty() -> item {
                Text("Sin servicios disponibles.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            else -> items(state.services, key = { it.id }) { service ->
                ServiceCard(
                    service = service,
                    compact = true,
                    actionLabel = "Reservar",
                    onAction = { onReserve(service.id) },
                )
            }
        }

        item {
            TextButton(
                onClick = onSeeServices,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Ver todos los servicios →")
            }
        }

        // "Sobre nosotros": quiénes somos, misión, visión y valores (texto que edita el administrador)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sobre nosotros", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Conoce quiénes somos, nuestra misión, visión y valores.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SecondaryButton("Conocer más", onAbout, Modifier.fillMaxWidth())
                }
            }
        }

        // Invitación a crear cuenta, solo para visitantes (la web la oculta con sesión iniciada).
        if (user == null) {
            item { SignUpCard(onGoToRegister = onGoToRegister, onGoToLogin = onGoToLogin) }
        }
    }
}

@Composable
private fun Hero(
    user: User?,
    onReserve: () -> Unit,
    onSeeServices: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (user != null) {
            Text(
                text = "Hola, ${user.nombre.ifBlank { "bienvenid@" }}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = buildAnnotatedString {
                append("Tu auto merece ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("brillar.") }
            },
            style = MaterialTheme.typography.displaySmall,
        )
        Text(
            text = "Limpieza y cuidado automotriz con calidad, confianza y atención personalizada.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(text = "Reservar servicio", onClick = onReserve)
        SecondaryButton(text = "Ver servicios", onClick = onSeeServices)
    }
}

@Composable
private fun SignUpCard(
    onGoToRegister: () -> Unit,
    onGoToLogin: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = "Crea tu cuenta para reservar fácilmente y dar seguimiento a tus servicios.",
                style = MaterialTheme.typography.bodyLarge,
            )
            PrimaryButton(text = "Crear cuenta gratis", onClick = onGoToRegister)
            SecondaryButton(text = "Ya tengo cuenta", onClick = onGoToLogin)
        }
    }
}
