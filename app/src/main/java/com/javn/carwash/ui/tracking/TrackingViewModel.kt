package com.javn.carwash.ui.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.OrderRepository
import com.javn.carwash.domain.model.Order
import com.javn.carwash.domain.model.OrderTracking
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Cada cuánto se refresca el seguimiento mientras la orden sigue abierta (POLL_MS de la web). */
private const val POLL_INTERVAL_MS = 10_000L

data class TrackingUiState(
    /** Carga inicial de la lista de órdenes. */
    val isLoading: Boolean = true,
    val orders: List<Order> = emptyList(),
    val error: String? = null,
    val query: String = "",
    val searchError: String? = null,
    val selectedOrderId: Int? = null,
    val tracking: OrderTracking? = null,
    /** Solo true la primera vez que se carga una orden (los refrescos son silenciosos). */
    val isTrackingLoading: Boolean = false,
    val trackingError: String? = null,
    /** Sube con cada "Reintentar"; la pantalla lo usa para reiniciar el refresco automático. */
    val retry: Int = 0,
)

@HiltViewModel
class TrackingViewModel @Inject constructor(
    private val orders: OrderRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TrackingUiState())
    val state: StateFlow<TrackingUiState> = _state.asStateFlow()

    /** La pantalla lo llama al tener sesión (y de nuevo si cambia el usuario). */
    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = orders.getOrders()
            _state.update { s ->
                val list = result.getOrNull() ?: s.orders
                s.copy(
                    isLoading = false,
                    orders = list,
                    error = result.exceptionOrNull()?.message,
                    // Como la web: si no hay una orden elegida se abre la primera.
                    selectedOrderId = s.selectedOrderId ?: list.firstOrNull()?.id,
                )
            }
        }
    }

    /** Sin sesión: se descarta lo cargado para no dejar datos de otro usuario en memoria. */
    fun reset() {
        _state.value = TrackingUiState(isLoading = false)
    }

    fun onQueryChange(value: String) = _state.update { it.copy(query = value, searchError = null) }

    fun select(orderId: Int) = _state.update {
        it.copy(
            selectedOrderId = orderId,
            searchError = null,
            trackingError = null,
            // Se conserva el seguimiento solo si es de la misma orden (para no parpadear al refrescar).
            tracking = it.tracking?.takeIf { current -> current.id == orderId },
        )
    }

    /** Busca por número de orden, número de cita o matrícula (igual que el formulario de la web). */
    fun search() {
        val s = _state.value
        val text = s.query.trim().uppercase()
        if (text.isEmpty()) return

        val match = s.orders.firstOrNull {
            it.id.toString() == text || it.idCita?.toString() == text || it.matricula.uppercase() == text
        }
        val numeric = if (text.all { it in '0'..'9' }) text.toIntOrNull() else null
        when {
            match != null -> select(match.id)
            // Un número que no está en la lista se consulta directo: la API dirá si existe.
            numeric != null -> select(numeric)
            else -> _state.update { it.copy(searchError = "No se encontró ninguna orden con ese dato.") }
        }
    }

    /** Reintento manual: la pantalla reinicia el refresco automático al cambiar `retry`. */
    fun refresh() = _state.update { it.copy(retry = it.retry + 1) }

    /**
     * Carga el seguimiento y lo repite cada 10 s hasta que la orden llegue al último paso. La pantalla
     * lo ejecuta solo mientras está visible (repeatOnLifecycle), igual que `!document.hidden` en la web.
     * Si la primera carga falla se detiene (no insiste a ciegas): "Reintentar" lo reanuda.
     */
    suspend fun pollTracking(orderId: Int) {
        while (true) {
            loadTracking(orderId)
            val s = _state.value
            val finished = s.tracking?.finalizada == true
            val neverLoaded = s.tracking == null && s.trackingError != null
            if (finished || neverLoaded) return
            delay(POLL_INTERVAL_MS)
        }
    }

    private suspend fun loadTracking(orderId: Int) {
        if (_state.value.tracking?.id != orderId) {
            _state.update { it.copy(isTrackingLoading = true, trackingError = null) }
        }
        val result = orders.getTracking(orderId)
        _state.update { s ->
            // Si mientras tanto se eligió otra orden, esta respuesta se descarta.
            if (s.selectedOrderId != orderId) {
                s
            } else {
                s.copy(
                    isTrackingLoading = false,
                    tracking = result.getOrNull() ?: s.tracking?.takeIf { it.id == orderId },
                    trackingError = result.exceptionOrNull()?.message,
                )
            }
        }
    }
}
