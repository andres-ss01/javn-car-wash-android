package com.javn.carwash.ui.booking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toMoney
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.vehicles.VehicleFormDialog

/** Fase 4: asistente de 4 pasos para agendar una cita (equivale a pages/reservar-cita.html). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingScreen(
    onClose: () -> Unit,
    onGoHome: () -> Unit,
    onGoVehicles: () -> Unit,
    onGoHistory: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val goBack: () -> Unit = { if (!viewModel.back()) onClose() }
    val inWizard = !state.loading && state.loadError == null && state.confirmation == null

    // "Atrás" del sistema: primero retrocede de paso; en el primer paso cierra el asistente.
    BackHandler(enabled = inWizard && state.step > 0) { viewModel.back() }

    Scaffold(
        modifier = modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Reservar cita", color = MaterialTheme.colorScheme.primary) },
                navigationIcon = {
                    IconButton(onClick = if (inWizard) goBack else onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            if (inWizard) {
                WizardButtons(
                    step = state.step,
                    submitting = state.submitting,
                    onBack = goBack,
                    onNext = viewModel::next,
                )
            }
        },
    ) { padding ->
        when {
            state.loading -> LoadingBox(modifier = Modifier.padding(padding))

            state.loadError != null -> ErrorMessage(
                message = "No se pudo preparar la reserva: ${state.loadError}",
                onRetry = viewModel::load,
                modifier = Modifier.padding(padding),
            )

            state.confirmation != null -> ConfirmationContent(
                state = state,
                onGoHome = onGoHome,
                onGoVehicles = onGoVehicles,
                onGoHistory = onGoHistory,
                modifier = Modifier.padding(padding),
            )

            else -> WizardContent(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.padding(padding),
            )
        }
    }

    state.vehicleForm?.let { form ->
        VehicleFormDialog(
            form = form,
            types = state.vehicleTypes,
            onChange = viewModel::onVehicleFormChange,
            onSubmit = viewModel::saveVehicle,
            onDismiss = viewModel::dismissVehicleForm,
        )
    }
}

@Composable
private fun WizardContent(
    state: BookingUiState,
    viewModel: BookingViewModel,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    // Cada paso empieza arriba.
    LaunchedEffect(state.step) { scroll.scrollTo(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StepBar(step = state.step)

        when (state.step) {
            0 -> VehicleStep(
                vehicles = state.vehicles,
                selectedId = state.vehicleId,
                onSelect = viewModel::selectVehicle,
                onAdd = viewModel::openVehicleForm,
            )

            1 -> ServicesStep(state = state, onToggle = viewModel::toggleService)

            2 -> DateTimeStep(
                state = state,
                today = viewModel.currentDay,
                onMonthChange = viewModel::changeMonth,
                onSelectDate = viewModel::selectDate,
                onSelectTime = viewModel::selectTime,
            )

            else -> ConfirmStep(
                state = state,
                onPaymentChange = viewModel::onPaymentChange,
                onNotesChange = viewModel::onNotesChange,
            )
        }

        state.error?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun WizardButtons(
    step: Int,
    submitting: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step > 0) {
                SecondaryButton(text = "Atrás", onClick = onBack, modifier = Modifier.weight(1f))
            }
            PrimaryButton(
                text = if (step == BOOKING_STEPS.lastIndex) "Agendar cita" else "Siguiente",
                onClick = onNext,
                loading = submitting,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ConfirmationContent(
    state: BookingUiState,
    onGoHome: () -> Unit,
    onGoVehicles: () -> Unit,
    onGoHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folio = state.confirmation?.folio
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = "¡Cita agendada!",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = buildString {
                if (folio != null) append("Folio #$folio\n")
                append(state.date?.longText() ?: "")
                state.time?.let { append(" a las $it") }
            },
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Total estimado: ${state.total.toMoney()}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(text = "Ver mis citas", onClick = onGoHistory, modifier = Modifier.padding(top = 12.dp))
        SecondaryButton(text = "Volver al inicio", onClick = onGoHome)
        SecondaryButton(text = "Mis vehículos", onClick = onGoVehicles)
    }
}
