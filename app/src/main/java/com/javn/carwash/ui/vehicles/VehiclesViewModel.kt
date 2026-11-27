package com.javn.carwash.ui.vehicles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.CatalogRepository
import com.javn.carwash.data.repository.VehicleRepository
import com.javn.carwash.domain.model.Vehicle
import com.javn.carwash.domain.model.VehicleType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VehiclesUiState(
    val isLoading: Boolean = true,
    val vehicles: List<Vehicle> = emptyList(),
    val types: List<VehicleType> = emptyList(),
    val error: String? = null,
    /** Formulario abierto (alta o edición); null = cerrado. */
    val form: VehicleForm? = null,
    /** Vehículo pendiente de confirmar para eliminar; null = sin diálogo. */
    val deleteTarget: Vehicle? = null,
    val deleting: Boolean = false,
    val deleteError: String? = null,
)

@HiltViewModel
class VehiclesViewModel @Inject constructor(
    private val vehicles: VehicleRepository,
    private val catalog: CatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(VehiclesUiState())
    val state: StateFlow<VehiclesUiState> = _state.asStateFlow()

    /** La pantalla lo llama al tener sesión (y de nuevo si cambia el usuario). */
    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val typesRequest = async { catalog.getVehicleTypes().getOrNull().orEmpty() }
            val result = vehicles.getVehicles()
            val types = typesRequest.await()
            _state.update {
                it.copy(
                    isLoading = false,
                    vehicles = result.getOrNull() ?: it.vehicles,
                    types = types.ifEmpty { it.types },
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    /** Sin sesión: se descarta lo cargado para no dejar datos de otro usuario en memoria. */
    fun reset() {
        _state.value = VehiclesUiState(isLoading = false)
    }

    // ---- Alta / edición ----

    fun openCreate() = openForm(VehicleForm())

    fun openEdit(vehicle: Vehicle) = openForm(VehicleForm.from(vehicle))

    private fun openForm(form: VehicleForm) {
        _state.update { it.copy(form = form) }
        // Si los tipos no llegaron al cargar, se reintenta al abrir el formulario.
        if (_state.value.types.isEmpty()) {
            viewModelScope.launch {
                val types = catalog.getVehicleTypes(forceRefresh = true).getOrNull().orEmpty()
                _state.update { it.copy(types = types.ifEmpty { it.types }) }
            }
        }
    }

    fun onFormChange(form: VehicleForm) = _state.update { it.copy(form = form) }

    fun dismissForm() = _state.update { it.copy(form = null) }

    fun submitForm() {
        val form = _state.value.form ?: return
        if (form.saving) return

        val checked = form.validated()
        if (checked.errors.isNotEmpty()) {
            _state.update { it.copy(form = checked) }
            return
        }

        // Edición sin cambios: no hay nada que enviar.
        val updateBody = if (checked.isEditing) checked.toUpdateRequest() else null
        if (checked.isEditing && updateBody == null) {
            _state.update { it.copy(form = null) }
            return
        }

        _state.update { it.copy(form = checked.copy(saving = true)) }
        viewModelScope.launch {
            val original = checked.original
            val result = if (original != null && updateBody != null) {
                vehicles.update(original.id, updateBody)
            } else {
                vehicles.create(checked.toCreateRequest())
            }
            if (result.isSuccess) {
                _state.update { it.copy(form = null) }
                load()
            } else {
                _state.update {
                    it.copy(form = it.form?.copy(saving = false, message = result.exceptionOrNull()?.message))
                }
            }
        }
    }

    // ---- Eliminar ----

    fun askDelete(vehicle: Vehicle) =
        _state.update { it.copy(deleteTarget = vehicle, deleteError = null, deleting = false) }

    fun dismissDelete() = _state.update { it.copy(deleteTarget = null, deleteError = null, deleting = false) }

    fun confirmDelete() {
        val target = _state.value.deleteTarget ?: return
        if (_state.value.deleting) return

        _state.update { it.copy(deleting = true, deleteError = null) }
        viewModelScope.launch {
            val result = vehicles.delete(target.id)
            if (result.isSuccess) {
                _state.update {
                    it.copy(
                        vehicles = it.vehicles.filterNot { v -> v.id == target.id },
                        deleteTarget = null,
                        deleting = false,
                    )
                }
            } else {
                // Por ejemplo: "el vehículo tiene citas". Se muestra dentro del diálogo.
                _state.update { it.copy(deleting = false, deleteError = result.exceptionOrNull()?.message) }
            }
        }
    }
}
