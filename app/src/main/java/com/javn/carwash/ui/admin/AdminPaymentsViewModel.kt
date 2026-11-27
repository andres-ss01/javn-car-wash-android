package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.AdminRepository
import com.javn.carwash.domain.model.Payment
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminPaymentsUiState(
    val isLoading: Boolean = true,
    val payments: List<Payment> = emptyList(),
    val error: String? = null,
    /** Clave de estado ("pendiente", "pagado"...); null = todos (filtro local). */
    val statusFilter: String? = null,
    val busyId: Int? = null,
    val actionError: String? = null,
    val notice: String? = null,
    val refundTarget: Payment? = null,
    val refunding: Boolean = false,
    val refundError: String? = null,
) {
    val visible: List<Payment>
        get() = payments.filter { statusFilter == null || it.estadoClave == statusFilter }
}

@HiltViewModel
class AdminPaymentsViewModel @Inject constructor(
    private val admin: AdminRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminPaymentsUiState())
    val state: StateFlow<AdminPaymentsUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.payments.isEmpty(), error = null) }
        viewModelScope.launch {
            val result = admin.getPayments()
            _state.update { s ->
                s.copy(
                    isLoading = false,
                    payments = result.getOrNull() ?: s.payments,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun reset() {
        _state.value = AdminPaymentsUiState(isLoading = false)
    }

    fun onStatusFilter(key: String?) = _state.update { it.copy(statusFilter = key) }

    fun dismissMessages() = _state.update { it.copy(actionError = null, notice = null) }

    fun markPaid(p: Payment) = change(p, "pagado", "Pago #${p.id} marcado como pagado.")

    fun reject(p: Payment) = change(p, "rechazado", "Pago #${p.id} rechazado.")

    private fun change(p: Payment, state: String, notice: String) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = p.id, actionError = null, notice = null) }
        viewModelScope.launch {
            val result = admin.setPaymentState(p.id, state)
            if (result.isSuccess) {
                _state.update { it.copy(busyId = null, notice = notice) }
                load()
            } else {
                _state.update { it.copy(busyId = null, actionError = result.exceptionOrNull()?.message) }
            }
        }
    }

    // ---- Reembolsar (con confirmación, como la web) ----

    fun askRefund(p: Payment) = _state.update { it.copy(refundTarget = p, refundError = null, refunding = false) }

    fun dismissRefund() {
        if (_state.value.refunding) return
        _state.update { it.copy(refundTarget = null, refundError = null) }
    }

    fun confirmRefund() {
        val target = _state.value.refundTarget ?: return
        if (_state.value.refunding) return
        _state.update { it.copy(refunding = true, refundError = null) }
        viewModelScope.launch {
            val result = admin.setPaymentState(target.id, "reembolsado")
            if (result.isSuccess) {
                _state.update { it.copy(refundTarget = null, refunding = false, notice = "Pago #${target.id} reembolsado.") }
                load()
            } else {
                _state.update { it.copy(refunding = false, refundError = result.exceptionOrNull()?.message) }
            }
        }
    }
}
