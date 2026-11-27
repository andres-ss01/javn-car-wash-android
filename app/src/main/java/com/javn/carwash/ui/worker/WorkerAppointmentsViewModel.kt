package com.javn.carwash.ui.worker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.WorkerRepository
import com.javn.carwash.domain.model.Appointment
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estados de cita que ofrece el filtro (los mismos de la web). */
val APPOINTMENT_FILTERS = listOf("programada", "confirmada", "en_curso", "completada", "cancelada", "no_asistio")

data class WorkerAppointmentsUiState(
    val isLoading: Boolean = true,
    val appointments: List<Appointment> = emptyList(),
    val error: String? = null,
    /** Clave normalizada ("programada"); null = todas. */
    val statusFilter: String? = null,
    val busyId: Int? = null,
    val actionError: String? = null,
    val notice: String? = null,
    val cancelTarget: Appointment? = null,
    val cancelling: Boolean = false,
    val cancelError: String? = null,
) {
    val visible: List<Appointment>
        get() = appointments.filter { statusFilter == null || it.estadoClave == statusFilter }
}

@HiltViewModel
class WorkerAppointmentsViewModel @Inject constructor(
    private val worker: WorkerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(WorkerAppointmentsUiState())
    val state: StateFlow<WorkerAppointmentsUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.appointments.isEmpty(), error = null) }
        viewModelScope.launch {
            val result = worker.getAppointments()
            _state.update { s ->
                s.copy(
                    isLoading = false,
                    appointments = result.getOrNull() ?: s.appointments,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun reset() {
        _state.value = WorkerAppointmentsUiState(isLoading = false)
    }

    fun onStatusFilter(key: String?) = _state.update { it.copy(statusFilter = key) }

    fun dismissMessages() = _state.update { it.copy(actionError = null, notice = null) }

    fun confirm(a: Appointment) = run(a.id, "Cita #${a.id} confirmada.") { worker.setAppointmentState(a.id, "confirmada") }

    fun noShow(a: Appointment) = run(a.id, "Cita #${a.id} marcada como no asistió.") { worker.setAppointmentState(a.id, "no_asistio") }

    /** "Recibir vehículo": crea la orden; aparecerá en la pestaña Órdenes. */
    fun receiveVehicle(a: Appointment) = run(a.id, "Vehículo recibido: se creó la orden de la cita #${a.id}.") { worker.receiveVehicle(a.id) }

    private fun run(id: Int, notice: String, call: suspend () -> Result<Unit>) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = id, actionError = null, notice = null) }
        viewModelScope.launch {
            val result = call()
            if (result.isSuccess) {
                _state.update { it.copy(busyId = null, notice = notice) }
                load()
            } else {
                _state.update { it.copy(busyId = null, actionError = result.exceptionOrNull()?.message) }
            }
        }
    }

    // ---- Cancelar (con confirmación, como la web) ----

    fun askCancel(a: Appointment) = _state.update { it.copy(cancelTarget = a, cancelError = null, cancelling = false) }

    fun dismissCancel() = _state.update { it.copy(cancelTarget = null, cancelError = null, cancelling = false) }

    fun confirmCancel() {
        val target = _state.value.cancelTarget ?: return
        if (_state.value.cancelling) return
        _state.update { it.copy(cancelling = true, cancelError = null) }
        viewModelScope.launch {
            val result = worker.setAppointmentState(target.id, "cancelada")
            if (result.isSuccess) {
                _state.update { it.copy(cancelTarget = null, cancelling = false, notice = "Cita #${target.id} cancelada.") }
                load()
            } else {
                _state.update { it.copy(cancelling = false, cancelError = result.exceptionOrNull()?.message) }
            }
        }
    }
}
