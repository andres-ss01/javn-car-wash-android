package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.BusinessRepository
import com.javn.carwash.domain.model.AdminServiceItem
import com.javn.carwash.domain.model.VehicleType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Formulario de servicio: `editingId == null` crea uno nuevo. `prices`: idTipoVehiculo -> texto del precio. */
data class ServiceForm(
    val editingId: Int? = null,
    val nombre: String = "",
    val descripcion: String = "",
    val duracion: String = "",
    val activo: Boolean = true,
    val prices: Map<Int, String> = emptyMap(),
    val errors: Map<String, String> = emptyMap(),
    val submitting: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = editingId != null
}

data class AdminServicesUiState(
    val isLoading: Boolean = true,
    val items: List<AdminServiceItem> = emptyList(),
    val types: List<VehicleType> = emptyList(),
    val error: String? = null,
    val form: ServiceForm? = null,
    val notice: String? = null,
)

private fun Double.plain(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()

/** Servicios y precios: agregar, editar (nombre, descripción, duración, precio por tipo) y activar / desactivar. */
@HiltViewModel
class AdminServicesViewModel @Inject constructor(
    private val business: BusinessRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminServicesUiState())
    val state: StateFlow<AdminServicesUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.items.isEmpty(), error = null) }
        viewModelScope.launch {
            val r = business.getAdminServices()
            _state.update {
                it.copy(
                    isLoading = false,
                    items = r.getOrNull()?.first ?: it.items,
                    types = r.getOrNull()?.second ?: it.types,
                    error = r.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    fun openCreate() = _state.update { it.copy(form = ServiceForm(), notice = null) }

    fun openEdit(item: AdminServiceItem) = _state.update { s ->
        val svc = item.service
        s.copy(
            form = ServiceForm(
                editingId = svc.id,
                nombre = svc.nombre,
                descripcion = svc.descripcion,
                duracion = svc.duracionMin.toString(),
                activo = item.activo,
                prices = svc.precios.mapNotNull { p -> p.idTipoVehiculo?.let { it to p.precio.plain() } }.toMap(),
            ),
            notice = null,
        )
    }

    fun dismissForm() {
        if (_state.value.form?.submitting == true) return
        _state.update { it.copy(form = null) }
    }

    private fun edit(key: String?, change: (ServiceForm) -> ServiceForm) = _state.update { s ->
        s.copy(form = s.form?.let { f -> change(f).copy(errors = if (key == null) f.errors else f.errors - key, error = null) })
    }

    fun onNombre(v: String) = edit("nombre") { it.copy(nombre = v.take(45)) }
    fun onDescripcion(v: String) = edit("descripcion") { it.copy(descripcion = v.take(255)) }
    fun onDuracion(v: String) = edit("duracion") { it.copy(duracion = v.filter(Char::isDigit).take(4)) }
    fun onActivo(v: Boolean) = edit(null) { it.copy(activo = v) }
    fun onPrice(typeId: Int, v: String) = edit("precio$typeId") {
        it.copy(prices = it.prices + (typeId to v.filter { c -> c.isDigit() || c == '.' }.take(9)))
    }

    fun submit() {
        val f = _state.value.form ?: return
        if (f.submitting) return
        val duracion = f.duracion.toIntOrNull()
        val parsed = f.prices.filterValues { it.isNotBlank() }.mapValues { it.value.toDoubleOrNull() }
        val errors = buildMap {
            if (f.nombre.isBlank()) put("nombre", "Ingresa el nombre")
            if (f.descripcion.isBlank()) put("descripcion", "Ingresa una descripción")
            if (duracion == null || duracion !in 1..1440) put("duracion", "Minutos entre 1 y 1440")
            parsed.forEach { (type, price) -> if (price == null || price < 0) put("precio$type", "Precio inválido") }
            if (parsed.isEmpty()) put("precios", "Pon al menos un precio")
        }
        if (errors.isNotEmpty()) {
            _state.update { it.copy(form = f.copy(errors = errors)) }
            return
        }
        _state.update { it.copy(form = f.copy(submitting = true)) }
        viewModelScope.launch {
            val r = business.saveService(
                id = f.editingId,
                nombre = f.nombre,
                descripcion = f.descripcion,
                duracionMin = duracion ?: 1,
                activo = f.activo,
                prices = parsed.mapValues { it.value ?: 0.0 },
            )
            if (r.isSuccess) {
                _state.update { it.copy(form = null, notice = if (f.isEditing) "Servicio actualizado." else "Servicio agregado.") }
                load()
            } else {
                _state.update { it.copy(form = it.form?.copy(submitting = false, error = r.exceptionOrNull()?.message)) }
            }
        }
    }
}
