package com.javn.carwash.ui.worker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.ScheduleRepository
import com.javn.carwash.domain.model.ScheduleDay
import com.javn.carwash.domain.model.ScheduleWorker
import com.javn.carwash.domain.model.Suggestion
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

private fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

data class WorkerScheduleUiState(
    val monday: LocalDate = mondayOf(LocalDate.now()),
    val isLoading: Boolean = true,
    val error: String? = null,
    /** Mi fila del cronograma en la semana mostrada (la API solo devuelve la del trabajador). */
    val me: ScheduleWorker? = null,
    /** Días cerrados de la semana mostrada. */
    val closedDates: Set<String> = emptySet(),
    /** Mi estado de hoy (de la semana actual, aunque se esté viendo otra). */
    val today: ScheduleDay? = null,
    val suggestions: List<Suggestion> = emptyList(),
    /** Qué se está guardando: "s<id>" para una sugerencia o la fecha de una ausencia. */
    val busyKey: String? = null,
    val notice: String? = null,
    val actionError: String? = null,
    /** Día tocado en la lista (abre el diálogo de ausencia). */
    val selectedDay: ScheduleDay? = null,
)

/** Fase 12: el trabajador ve su semana, responde sugerencias y avisa "ausente solo ese día". */
@HiltViewModel
class WorkerScheduleViewModel @Inject constructor(
    private val repo: ScheduleRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(WorkerScheduleUiState())
    val state: StateFlow<WorkerScheduleUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch { refresh() }
    }

    /** Recarga la semana mostrada, la de hoy (si es otra) y mis sugerencias, en paralelo. */
    private suspend fun refresh() = kotlinx.coroutines.coroutineScope {
        val monday = _state.value.monday
        val currentMonday = mondayOf(LocalDate.now())
        val week = async { repo.getWeek(monday) }
        val current = if (monday != currentMonday) async { repo.getWeek(currentMonday) } else null
        val suggestions = async { repo.getMySuggestions() }

        val weekResult = week.await()
        val todayWeek = current?.await()?.getOrNull() ?: weekResult.getOrNull().takeIf { monday == currentMonday }
        val todayStr = LocalDate.now().toString()
        val suggestionsResult = suggestions.await()

        _state.update { s ->
            val shown = weekResult.getOrNull()
            s.copy(
                isLoading = false,
                error = weekResult.exceptionOrNull()?.message,
                me = shown?.trabajadores?.firstOrNull() ?: s.me.takeIf { shown == null },
                closedDates = shown?.dias?.filter { it.cerrado }?.map { it.fecha }?.toSet() ?: s.closedDates,
                today = todayWeek?.trabajadores?.firstOrNull()?.dias?.firstOrNull { it.fecha == todayStr } ?: s.today,
                suggestions = suggestionsResult.getOrNull() ?: s.suggestions,
            )
        }
    }

    fun previousWeek() = moveTo(_state.value.monday.minusWeeks(1))

    fun nextWeek() = moveTo(_state.value.monday.plusWeeks(1))

    fun thisWeek() = moveTo(mondayOf(LocalDate.now()))

    private fun moveTo(monday: LocalDate) {
        if (monday == _state.value.monday) return
        _state.update { it.copy(monday = monday, me = null) }
        load()
    }

    fun answer(suggestion: Suggestion, accept: Boolean) = act(
        key = "s${suggestion.id}",
        success = if (accept) {
            if (suggestion.isRest) "Listo: descansas ese día." else "¡Gracias! Quedó anotado que vienes ese día."
        } else {
            "Sugerencia rechazada. Tu día queda como estaba."
        },
    ) { repo.answerSuggestion(suggestion.id, accept) }

    fun selectDay(day: ScheduleDay) {
        _state.update { it.copy(selectedDay = day, actionError = null) }
    }

    fun dismissDay() {
        if (_state.value.busyKey != null) return
        _state.update { it.copy(selectedDay = null) }
    }

    /** "Ausente solo ese día": no cambia la plantilla y avisa a los administradores. */
    fun markAbsent(day: ScheduleDay) = act(day.fecha, "Avisamos al administrador que no vienes.") {
        repo.registerAbsence(day.fecha)
    }

    fun cancelAbsence(day: ScheduleDay) = act(day.fecha, "Ausencia cancelada: vuelves a tu horario normal.") {
        repo.cancelAbsence(day.fecha)
    }

    fun clearMessages() {
        _state.update { it.copy(notice = null, actionError = null) }
    }

    private fun act(key: String, success: String, action: suspend () -> Result<Unit>) {
        if (_state.value.busyKey != null) return
        _state.update { it.copy(busyKey = key, notice = null, actionError = null) }
        viewModelScope.launch {
            val result = action()
            // Aunque falle se recarga: p. ej. la sugerencia pudo expirar o el admin cambió el día.
            refresh()
            _state.update {
                it.copy(
                    busyKey = null,
                    selectedDay = if (result.isSuccess) null else it.selectedDay,
                    notice = if (result.isSuccess) success else null,
                    actionError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun reset() {
        loadJob?.cancel()
        _state.value = WorkerScheduleUiState(isLoading = false)
    }
}
