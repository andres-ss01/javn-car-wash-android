package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.BusinessRepository
import com.javn.carwash.domain.model.PayrollWeek
import com.javn.carwash.domain.model.WorkerPayWeek
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminPayrollUiState(
    val monday: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val isLoading: Boolean = true,
    val week: PayrollWeek? = null,
    val error: String? = null,
    /** Semanas cerradas de todos los trabajadores, agrupadas por lunes (más recientes primero). */
    val history: List<Pair<String, List<WorkerPayWeek>>> = emptyList(),
)

/** Equipo ▸ Nómina: pago de la semana por trabajador y el historial de semanas cerradas. */
@HiltViewModel
class AdminPayrollViewModel @Inject constructor(
    private val business: BusinessRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminPayrollUiState())
    val state: StateFlow<AdminPayrollUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun load() {
        val monday = _state.value.monday
        _state.update { it.copy(isLoading = true, error = null) }
        job?.cancel()
        job = viewModelScope.launch {
            val week = async { business.getPayrollWeek(monday) }
            val history = async { business.getPayrollHistory(limit = 120) }
            val w = week.await()
            val h = history.await().getOrNull()
            _state.update { s ->
                s.copy(
                    isLoading = false,
                    week = w.getOrNull(),
                    error = w.exceptionOrNull()?.message,
                    history = h?.groupBy { it.semana }?.toList()?.sortedByDescending { it.first } ?: s.history,
                )
            }
        }
    }

    fun previousWeek() = move(_state.value.monday.minusWeeks(1))
    fun nextWeek() = move(_state.value.monday.plusWeeks(1))
    fun thisWeek() = move(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))

    private fun move(monday: LocalDate) {
        if (monday == _state.value.monday) return
        _state.update { it.copy(monday = monday, week = null) }
        load()
    }
}
