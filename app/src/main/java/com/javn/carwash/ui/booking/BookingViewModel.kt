package com.javn.carwash.ui.booking

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.remote.dto.AppointmentRequest
import com.javn.carwash.data.repository.AppointmentRepository
import com.javn.carwash.data.repository.CatalogRepository
import com.javn.carwash.data.repository.VehicleRepository
import com.javn.carwash.domain.model.BookingConfirmation
import com.javn.carwash.domain.model.PaymentMethod
import com.javn.carwash.domain.model.Service
import com.javn.carwash.domain.model.Vehicle
import com.javn.carwash.domain.model.VehicleType
import com.javn.carwash.ui.navigation.Routes
import com.javn.carwash.ui.vehicles.VehicleForm
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pasos del asistente (mismos que la web): vehículo, servicios, fecha y hora, confirmar. */
val BOOKING_STEPS = listOf("Vehículo", "Servicios", "Fecha y hora", "Confirmar")

data class BookingUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val vehicles: List<Vehicle> = emptyList(),
    val vehicleTypes: List<VehicleType> = emptyList(),
    val services: List<Service> = emptyList(),
    /** Días abiertos (1 = lunes ... 7 = domingo); vacío = sin restricción. */
    val openDays: Set<Int> = emptySet(),

    val step: Int = 0,
    val vehicleId: Int? = null,
    val selectedServiceIds: Set<Int> = emptySet(),
    val month: YearMonth = YearMonth.now(),
    val date: LocalDate? = null,
    val slots: List<String> = emptyList(),
    val slotsLoading: Boolean = false,
    val slotsError: String? = null,
    val time: String? = null,
    val payment: PaymentMethod = PaymentMethod.EFECTIVO,
    val notes: String = "",

    val error: String? = null,
    val submitting: Boolean = false,
    val confirmation: BookingConfirmation? = null,
    /** Alta de vehículo desde el paso 1; null = cerrado. */
    val vehicleForm: VehicleForm? = null,
) {
    val selectedVehicle: Vehicle? get() = vehicles.firstOrNull { it.id == vehicleId }
    val chosenServices: List<Service> get() = services.filter { it.id in selectedServiceIds }

    /** Precio del servicio según el tipo del vehículo elegido. */
    fun priceOf(service: Service): Double =
        service.precioPara(selectedVehicle?.idTipoVehiculo, selectedVehicle?.tipo)

    val total: Double get() = chosenServices.sumOf { priceOf(it) }
    val minutes: Int get() = chosenServices.sumOf { it.duracionMin }
}

@HiltViewModel
class BookingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val vehicleRepo: VehicleRepository,
    private val catalog: CatalogRepository,
    private val appointments: AppointmentRepository,
) : ViewModel() {

    private val presetServiceId: Int? =
        savedStateHandle.get<Int>(Routes.SERVICE_ARG)?.takeIf { it != Routes.NO_ID }
    private val presetVehicleId: Int? =
        savedStateHandle.get<Int>(Routes.VEHICLE_ARG)?.takeIf { it != Routes.NO_ID }

    private val today: LocalDate = LocalDate.now()
    private val _state = MutableStateFlow(BookingUiState(month = YearMonth.from(today)))
    val state: StateFlow<BookingUiState> = _state.asStateFlow()

    private var slotsJob: Job? = null

    init {
        load()
    }

    val currentDay: LocalDate get() = today

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            val vehiclesRequest = async { vehicleRepo.getVehicles() }
            val servicesRequest = async { catalog.getServices() }
            val typesRequest = async { catalog.getVehicleTypes() }
            // Los horarios solo sirven para marcar días cerrados: si fallan, no se bloquea ningún día.
            val scheduleRequest = async { appointments.getOpenDays() }

            val vehicles = vehiclesRequest.await()
            val services = servicesRequest.await()
            val types = typesRequest.await().getOrNull().orEmpty()
            val openDays = scheduleRequest.await().getOrNull().orEmpty()

            val failure = vehicles.exceptionOrNull() ?: services.exceptionOrNull()
            if (failure != null) {
                _state.update { it.copy(loading = false, loadError = failure.message) }
                return@launch
            }

            val vehicleList = vehicles.getOrThrow()
            val serviceList = services.getOrThrow()
            _state.update {
                it.copy(
                    loading = false,
                    vehicles = vehicleList,
                    services = serviceList,
                    vehicleTypes = types,
                    openDays = openDays,
                    // Solo se respetan preselecciones que existan de verdad.
                    vehicleId = it.vehicleId
                        ?: presetVehicleId?.takeIf { id -> vehicleList.any { v -> v.id == id } },
                    selectedServiceIds = it.selectedServiceIds.ifEmpty {
                        presetServiceId?.takeIf { id -> serviceList.any { s -> s.id == id } }
                            ?.let { id -> setOf(id) }
                            .orEmpty()
                    },
                )
            }
        }
    }

    // ---- Selección ----

    fun selectVehicle(id: Int) = _state.update { it.copy(vehicleId = id, error = null) }

    fun toggleService(id: Int) {
        // Los horarios dependen de los servicios (duración): al cambiarlos se descartan.
        slotsJob?.cancel()
        _state.update {
            val next = if (id in it.selectedServiceIds) it.selectedServiceIds - id else it.selectedServiceIds + id
            it.copy(
                selectedServiceIds = next,
                time = null,
                slots = emptyList(),
                slotsLoading = false,
                slotsError = null,
                error = null,
            )
        }
    }

    fun changeMonth(delta: Long) = _state.update { it.copy(month = it.month.plusMonths(delta)) }

    fun selectDate(date: LocalDate) {
        _state.update { it.copy(date = date, time = null, error = null) }
        loadSlots()
    }

    fun selectTime(time: String) = _state.update { it.copy(time = time, error = null) }

    fun onPaymentChange(payment: PaymentMethod) = _state.update { it.copy(payment = payment) }

    fun onNotesChange(notes: String) = _state.update { it.copy(notes = notes.take(MAX_NOTES)) }

    private fun loadSlots() {
        val current = _state.value
        val date = current.date ?: return
        if (current.selectedServiceIds.isEmpty()) return

        slotsJob?.cancel()
        _state.update { it.copy(slots = emptyList(), slotsLoading = true, slotsError = null) }
        slotsJob = viewModelScope.launch {
            val result = appointments.getAvailability(date, current.selectedServiceIds)
            _state.update {
                it.copy(
                    slotsLoading = false,
                    slots = result.getOrNull().orEmpty(),
                    slotsError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    // ---- Navegación entre pasos ----

    /** Avanza validando el paso actual; en el último paso agenda la cita. */
    fun next() {
        val current = _state.value
        if (current.submitting) return

        val problem = when (current.step) {
            0 -> if (current.vehicleId == null) "Selecciona o agrega un vehículo" else null
            1 -> if (current.selectedServiceIds.isEmpty()) "Elige al menos un servicio" else null
            2 -> if (current.date == null || current.time == null) "Elige fecha y horario" else null
            else -> null
        }
        if (problem != null) {
            _state.update { it.copy(error = problem) }
            return
        }

        if (current.step < BOOKING_STEPS.lastIndex) {
            _state.update { it.copy(step = it.step + 1, error = null) }
            // Igual que la web: al llegar a "Fecha y hora" se vuelven a pedir los horarios del día elegido.
            if (current.step + 1 == 2) loadSlots()
        } else {
            submit()
        }
    }

    /** Retrocede un paso. Devuelve false si ya estaba en el primero (la pantalla entonces se cierra). */
    fun back(): Boolean {
        if (_state.value.submitting) return true
        if (_state.value.step == 0) return false
        _state.update { it.copy(step = it.step - 1, error = null) }
        return true
    }

    private fun submit() {
        val current = _state.value
        val vehicleId = current.vehicleId ?: return
        val date = current.date ?: return
        val time = current.time ?: return

        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val extra = current.notes.trim().let { if (it.isEmpty()) "" else " $it" }
            val request = AppointmentRequest(
                idVehiculo = vehicleId,
                fechaHoraInicio = "$date $time",
                servicios = current.selectedServiceIds.toList(),
                notas = "Pago preferido: ${current.payment.apiValue}.$extra",
            )
            val result = appointments.create(request)
            _state.update {
                it.copy(
                    submitting = false,
                    confirmation = result.getOrNull(),
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    // ---- Alta de vehículo desde el paso 1 ----

    fun openVehicleForm() = _state.update { it.copy(vehicleForm = VehicleForm()) }

    fun onVehicleFormChange(form: VehicleForm) = _state.update { it.copy(vehicleForm = form) }

    fun dismissVehicleForm() = _state.update { it.copy(vehicleForm = null) }

    fun saveVehicle() {
        val form = _state.value.vehicleForm ?: return
        if (form.saving) return

        val checked = form.validated()
        if (checked.errors.isNotEmpty()) {
            _state.update { it.copy(vehicleForm = checked) }
            return
        }

        _state.update { it.copy(vehicleForm = checked.copy(saving = true)) }
        viewModelScope.launch {
            val created = vehicleRepo.create(checked.toCreateRequest())
            if (created.isFailure) {
                _state.update {
                    it.copy(vehicleForm = it.vehicleForm?.copy(saving = false, message = created.exceptionOrNull()?.message))
                }
                return@launch
            }

            // Se vuelve a pedir la lista y se selecciona el nuevo (por id, o el último si la API no lo devolvió).
            val newId = created.getOrNull()
            val refreshed = vehicleRepo.getVehicles().getOrNull()
            _state.update {
                val list = refreshed ?: it.vehicles
                it.copy(
                    vehicles = list,
                    vehicleId = newId?.takeIf { id -> list.any { v -> v.id == id } }
                        ?: list.lastOrNull()?.id
                        ?: it.vehicleId,
                    vehicleForm = null,
                    error = if (refreshed == null) "Vehículo agregado, pero no se pudo actualizar la lista" else null,
                )
            }
        }
    }

    private companion object {
        const val MAX_NOTES = 200
    }
}
