package com.javn.carwash.ui.worker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.core.ApiException
import com.javn.carwash.data.remote.dto.PaymentRequest
import com.javn.carwash.data.repository.WorkerRepository
import com.javn.carwash.domain.model.AdminUser
import com.javn.carwash.domain.model.WorkerOrder
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Formulario "Registrar pago" (equivale a `paymentForm()` de la web). */
data class PaymentForm(
    val monto: String = "",
    val metodo: String = "efectivo",
    val referencia: String = "",
    val ultimos4: String = "",
    val marca: String = "",
    val montoError: String? = null,
    val referenciaError: String? = null,
    val ultimos4Error: String? = null,
    val submitting: Boolean = false,
    /** Error del servidor, se muestra dentro del diálogo. */
    val error: String? = null,
)

data class WorkerOrdersUiState(
    val isLoading: Boolean = true,
    val orders: List<WorkerOrder> = emptyList(),
    val error: String? = null,
    /** Orden que se está avanzando (bloquea sus botones). */
    val busyId: Int? = null,
    val actionError: String? = null,
    val notice: String? = null,
    val paymentTarget: WorkerOrder? = null,
    /** true = al registrar el pago se termina la orden (último paso). */
    val finishAfterPayment: Boolean = false,
    val form: PaymentForm = PaymentForm(),
    /** Fase 9 (administrador): orden a la que se asigna un trabajador; null = sin diálogo. */
    val assignTarget: WorkerOrder? = null,
    val workers: List<AdminUser> = emptyList(),
    val loadingWorkers: Boolean = false,
    val selectedWorkerId: Int? = null,
    val assigning: Boolean = false,
    val assignError: String? = null,
)

@HiltViewModel
class WorkerOrdersViewModel @Inject constructor(
    private val worker: WorkerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(WorkerOrdersUiState())
    val state: StateFlow<WorkerOrdersUiState> = _state.asStateFlow()

    fun load() {
        // Con datos ya cargados se actualiza sin tapar la lista con el indicador de carga.
        _state.update { it.copy(isLoading = it.orders.isEmpty(), error = null) }
        viewModelScope.launch {
            val result = worker.getOpenOrders()
            _state.update { s ->
                s.copy(
                    isLoading = false,
                    orders = result.getOrNull() ?: s.orders,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    /** Sin sesión de trabajador: se descartan los datos. */
    fun reset() {
        _state.value = WorkerOrdersUiState(isLoading = false)
    }

    fun dismissMessages() = _state.update { it.copy(actionError = null, notice = null) }

    // ---- Avanzar estado ----

    fun advance(order: WorkerOrder) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = order.id, actionError = null, notice = null) }
        viewModelScope.launch {
            val result = worker.advance(order.id)
            val error = result.exceptionOrNull()
            if (result.isSuccess) {
                val msg = if (order.nextIsLast) {
                    "Orden #${order.id} terminada y cobrada. El cliente fue notificado."
                } else {
                    "Orden #${order.id} avanzada. El cliente fue notificado."
                }
                _state.update { it.copy(busyId = null, notice = msg) }
                load()
            } else if ((error as? ApiException)?.code == 409 && order.nextIsLast && order.hasBalance) {
                // El servidor no deja terminar sin cobrar: se abre el cobro y, al registrarlo, se termina.
                _state.update { it.copy(busyId = null) }
                openPayment(order, finishAfter = true)
            } else {
                // Por ejemplo "la orden ya está en el último estado": se muestra el mensaje del servidor.
                _state.update { it.copy(busyId = null, actionError = result.exceptionOrNull()?.message) }
            }
        }
    }

    // ---- Asignar trabajador (administrador) ----

    fun openAssign(order: WorkerOrder) {
        _state.update {
            it.copy(
                assignTarget = order, selectedWorkerId = null, assigning = false, assignError = null,
                loadingWorkers = true, actionError = null, notice = null,
            )
        }
        viewModelScope.launch {
            val result = worker.getActiveWorkers()
            _state.update {
                it.copy(
                    loadingWorkers = false,
                    workers = result.getOrNull() ?: emptyList(),
                    assignError = result.exceptionOrNull()?.message?.let { m -> "No se pudo cargar la lista de trabajadores: $m" },
                )
            }
        }
    }

    fun selectWorker(id: Int) = _state.update { it.copy(selectedWorkerId = id, assignError = null) }

    fun dismissAssign() {
        if (_state.value.assigning) return
        _state.update { it.copy(assignTarget = null, assignError = null) }
    }

    fun confirmAssign() {
        val target = _state.value.assignTarget ?: return
        val workerId = _state.value.selectedWorkerId
        if (_state.value.assigning) return
        if (workerId == null) {
            _state.update { it.copy(assignError = "Elige un trabajador") }
            return
        }
        _state.update { it.copy(assigning = true, assignError = null) }
        viewModelScope.launch {
            val result = worker.assignWorker(target.id, workerId)
            if (result.isSuccess) {
                _state.update { it.copy(assignTarget = null, assigning = false, notice = "Trabajador asignado a la orden #${target.id}.") }
                load()
            } else {
                _state.update { it.copy(assigning = false, assignError = result.exceptionOrNull()?.message) }
            }
        }
    }

    // ---- Cobrar ----

    /** `finishAfter`: al registrar el pago se termina la orden ("Cobrar y terminar"). */
    fun openPayment(order: WorkerOrder, finishAfter: Boolean = false) {
        val suggested = order.saldo?.takeIf { it > 0 }?.let { amountText(it) }.orEmpty()
        _state.update {
            it.copy(
                paymentTarget = order,
                finishAfterPayment = finishAfter,
                form = PaymentForm(monto = suggested),
                actionError = null,
                notice = null,
            )
        }
    }

    /** Botón principal de la orden: en el último paso cobra primero si falta pagar. */
    fun advanceOrCharge(order: WorkerOrder) {
        if (order.nextIsLast && order.hasBalance) openPayment(order, finishAfter = true) else advance(order)
    }

    fun dismissPayment() {
        if (_state.value.form.submitting) return
        _state.update { it.copy(paymentTarget = null, finishAfterPayment = false, form = PaymentForm()) }
    }

    fun onMonto(value: String) = updateForm { it.copy(monto = value.filter { c -> c.isDigit() || c == '.' || c == ',' }, montoError = null, error = null) }

    fun onMetodo(value: String) = updateForm { it.copy(metodo = value, referenciaError = null, ultimos4Error = null, error = null) }

    fun onReferencia(value: String) = updateForm { it.copy(referencia = value.take(80), referenciaError = null, error = null) }

    fun onUltimos4(value: String) = updateForm { it.copy(ultimos4 = value.filter(Char::isDigit).take(4), ultimos4Error = null, error = null) }

    fun onMarca(value: String) = updateForm { it.copy(marca = value.take(20), error = null) }

    private fun updateForm(change: (PaymentForm) -> PaymentForm) = _state.update { it.copy(form = change(it.form)) }

    fun submitPayment() {
        val target = _state.value.paymentTarget ?: return
        val form = _state.value.form
        if (form.submitting) return

        val amount = form.monto.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
        val montoError = if (amount == null) "Monto mayor a 0" else null
        val isCash = form.metodo == "efectivo"
        val isCard = form.metodo == "tarjeta"
        val referenciaError = if (!isCash && form.referencia.isBlank()) "Tarjeta y transferencia requieren referencia" else null
        val ultimos4Error = if (isCard && form.ultimos4.isNotEmpty() && form.ultimos4.length != 4) "4 dígitos" else null
        if (amount == null || referenciaError != null || ultimos4Error != null) {
            updateForm { it.copy(montoError = montoError, referenciaError = referenciaError, ultimos4Error = ultimos4Error) }
            return
        }

        updateForm { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val request = PaymentRequest(
                idOrden = target.id,
                monto = amount,
                metodo = form.metodo,
                referencia = form.referencia.trim().takeIf { !isCash && it.isNotEmpty() },
                ultimos4 = form.ultimos4.takeIf { isCard && it.isNotEmpty() },
                marcaTarjeta = form.marca.trim().takeIf { isCard && it.isNotEmpty() },
            )
            val result = worker.charge(request)
            if (result.isSuccess) {
                val finish = _state.value.finishAfterPayment
                _state.update {
                    it.copy(
                        paymentTarget = null,
                        finishAfterPayment = false,
                        form = PaymentForm(),
                        notice = "Pago registrado en la orden #${target.id}.",
                    )
                }
                // "Cobrar y terminar": con el pago registrado, se pasa al último estado
                if (finish && amount + 0.005 >= (target.saldo ?: 0.0)) {
                    advance(target.copy(saldo = 0.0))
                } else {
                    load()
                }
            } else {
                updateForm { it.copy(submitting = false, error = result.exceptionOrNull()?.message) }
            }
        }
    }

    private fun amountText(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
}
