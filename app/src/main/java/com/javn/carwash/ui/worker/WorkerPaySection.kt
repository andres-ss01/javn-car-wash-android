package com.javn.carwash.ui.worker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.BusinessRepository
import com.javn.carwash.domain.model.WorkerPayWeek
import com.javn.carwash.ui.components.PayWeekCard
import com.javn.carwash.ui.theme.TextMuted
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WorkerPayUiState(
    val isLoading: Boolean = true,
    val current: WorkerPayWeek? = null,
    val history: List<WorkerPayWeek> = emptyList(),
    val error: String? = null,
)

/** Pago del trabajador: semana en curso y semanas anteriores (las suyas). */
@HiltViewModel
class WorkerPayViewModel @Inject constructor(
    private val business: BusinessRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(WorkerPayUiState())
    val state: StateFlow<WorkerPayUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            val week = async { business.getPayrollWeek(LocalDate.now()) }
            val history = async { business.getPayrollHistory(limit = 24) }
            val w = week.await()
            val h = history.await()
            _state.update {
                it.copy(
                    isLoading = false,
                    current = w.getOrNull()?.trabajadores?.firstOrNull() ?: it.current,
                    history = h.getOrNull() ?: it.history,
                    error = (w.exceptionOrNull() ?: h.exceptionOrNull())?.message,
                )
            }
        }
    }
}

/**
 * "Mi pago" dentro de Mi semana. `refreshKey` cambia cuando el trabajador acepta una sugerencia
 * o marca una ausencia, para recalcular el pago.
 */
@Composable
fun WorkerPaySection(refreshKey: Any?, viewModel: WorkerPayViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAll by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(refreshKey) { viewModel.load() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Mi pago", style = MaterialTheme.typography.titleMedium)
        when {
            state.current != null -> PayWeekCard(state.current!!, showName = false)
            state.isLoading -> Text("Calculando…", color = TextMuted)
            else -> Text(state.error ?: "Aún no hay pago registrado.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "Cada día trabajado se paga completo; si aceptas descansar por sugerencia del sistema, se paga la mitad.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        if (state.history.isNotEmpty()) {
            Text("Semanas anteriores", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            val visible = if (showAll) state.history else state.history.take(4)
            visible.forEach { PayWeekCard(it, showName = false) }
            if (state.history.size > 4) {
                TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "Ver menos" else "Ver todas (${state.history.size})")
                }
            }
        }
    }
}
