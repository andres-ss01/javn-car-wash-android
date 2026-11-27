package com.javn.carwash.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.AppointmentRepository
import com.javn.carwash.domain.model.Appointment
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val isLoading: Boolean = true,
    val appointments: List<Appointment> = emptyList(),
    val error: String? = null,
    /** Texto del buscador (vehículo o matrícula). */
    val query: String = "",
    /** Estado elegido en los filtros (clave normalizada, p. ej. "programada"); null = todos. */
    val statusFilter: String? = null,
    /** Cita pendiente de confirmar para cancelar; null = sin diálogo. */
    val cancelTarget: Appointment? = null,
    val cancelling: Boolean = false,
    val cancelError: String? = null,
) {
    /** Estados presentes en las citas, sin repetir, como pares (clave, texto) para los filtros. */
    val statuses: List<Pair<String, String>>
        get() = appointments.distinctBy { it.estadoClave }.map { it.estadoClave to it.estadoLegible }

    /** Citas que cumplen el buscador y el filtro de estado (filtrado local, como en la web). */
    val visible: List<Appointment>
        get() {
            val text = query.trim()
            return appointments.filter { appointment ->
                (statusFilter == null || appointment.estadoClave == statusFilter) &&
                    (text.isEmpty() || appointment.vehiculo.contains(text, ignoreCase = true))
            }
        }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val appointments: AppointmentRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    /** La pantalla lo llama al tener sesión (y de nuevo si cambia el usuario). */
    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = appointments.getAppointments()
            _state.update { s ->
                val list = result.getOrNull() ?: s.appointments
                s.copy(
                    isLoading = false,
                    appointments = list,
                    error = result.exceptionOrNull()?.message,
                    // Si ya no queda ninguna cita con ese estado (p. ej. se canceló la última), se quita el filtro.
                    statusFilter = s.statusFilter?.takeIf { key -> list.any { it.estadoClave == key } },
                )
            }
        }
    }

    /** Sin sesión: se descarta lo cargado para no dejar datos de otro usuario en memoria. */
    fun reset() {
        _state.value = HistoryUiState(isLoading = false)
    }

    fun onQueryChange(value: String) = _state.update { it.copy(query = value) }

    fun onStatusFilter(key: String?) = _state.update { it.copy(statusFilter = key) }

    // ---- Cancelar ----

    fun askCancel(appointment: Appointment) =
        _state.update { it.copy(cancelTarget = appointment, cancelError = null, cancelling = false) }

    fun dismissCancel() = _state.update { it.copy(cancelTarget = null, cancelError = null, cancelling = false) }

    fun confirmCancel() {
        val target = _state.value.cancelTarget ?: return
        if (_state.value.cancelling) return

        _state.update { it.copy(cancelling = true, cancelError = null) }
        viewModelScope.launch {
            val result = appointments.cancel(target.id)
            if (result.isSuccess) {
                _state.update { it.copy(cancelTarget = null, cancelling = false) }
                load()
            } else {
                // Se muestra dentro del diálogo (p. ej. "la cita ya no se puede cancelar").
                _state.update { it.copy(cancelling = false, cancelError = result.exceptionOrNull()?.message) }
            }
        }
    }
}
