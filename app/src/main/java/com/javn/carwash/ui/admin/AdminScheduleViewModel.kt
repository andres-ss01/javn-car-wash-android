package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.ScheduleRepository
import com.javn.carwash.domain.model.ScheduleDay
import com.javn.carwash.domain.model.ScheduleWorker
import com.javn.carwash.domain.model.WeekSchedule
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Casilla abierta en el diálogo de edición (un trabajador en una fecha). */
data class ScheduleCell(val worker: ScheduleWorker, val day: ScheduleDay)

data class AdminScheduleUiState(
    val monday: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val isLoading: Boolean = true,
    val week: WeekSchedule? = null,
    val error: String? = null,
    val editing: ScheduleCell? = null,
    val saving: Boolean = false,
    val actionError: String? = null,
)

/** Fase 10: cronograma semanal del administrador (plantilla + excepciones de un día). */
@HiltViewModel
class AdminScheduleViewModel @Inject constructor(
    private val repo: ScheduleRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminScheduleUiState())
    val state: StateFlow<AdminScheduleUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    fun load() {
        val monday = _state.value.monday
        _state.update { it.copy(isLoading = true, error = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            repo.getWeek(monday)
                .onSuccess { week -> _state.update { it.copy(isLoading = false, week = week) } }
                .onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    fun previousWeek() = moveTo(_state.value.monday.minusWeeks(1))

    fun nextWeek() = moveTo(_state.value.monday.plusWeeks(1))

    fun thisWeek() = moveTo(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))

    private fun moveTo(monday: LocalDate) {
        if (monday == _state.value.monday && _state.value.week != null) return
        _state.update { it.copy(monday = monday, week = null) }
        load()
    }

    fun open(worker: ScheduleWorker, day: ScheduleDay) {
        _state.update { it.copy(editing = ScheduleCell(worker, day), actionError = null) }
    }

    fun dismiss() {
        if (_state.value.saving) return
        _state.update { it.copy(editing = null, actionError = null) }
    }

    /** Cambia la plantilla: trabaja (o no) todos los días de la semana de esa casilla. */
    fun setTemplate(works: Boolean) {
        val cell = _state.value.editing ?: return
        save { repo.setTemplate(cell.worker.id, cell.day.dia, works) }
    }

    /** Excepción de esa fecha: "descansa" | "trabaja" | "ausente"; null = quitarla (rige la plantilla). */
    fun setException(state: String?) {
        val cell = _state.value.editing ?: return
        if (state == cell.day.excepcionApi) return
        save { repo.setException(cell.worker.id, cell.day.fecha, state) }
    }

    private fun save(action: suspend () -> Result<Unit>) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, actionError = null) }
        viewModelScope.launch {
            action()
                .onSuccess {
                    val week = repo.getWeek(_state.value.monday).getOrNull()
                    _state.update { s ->
                        val updated = week ?: s.week
                        // El diálogo sigue abierto con la casilla ya actualizada, para ver el cambio.
                        val editing = s.editing?.let { c ->
                            val w = updated?.trabajadores?.firstOrNull { it.id == c.worker.id }
                            val d = w?.dias?.firstOrNull { it.fecha == c.day.fecha }
                            if (w != null && d != null) ScheduleCell(w, d) else c
                        }
                        s.copy(saving = false, week = updated, editing = editing)
                    }
                }
                .onFailure { e -> _state.update { it.copy(saving = false, actionError = e.message) } }
        }
    }
}
