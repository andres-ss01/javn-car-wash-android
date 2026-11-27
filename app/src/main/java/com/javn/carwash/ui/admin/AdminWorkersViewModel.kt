package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.core.Validators
import com.javn.carwash.data.repository.AdminRepository
import com.javn.carwash.data.repository.BusinessRepository
import com.javn.carwash.data.repository.WorkerDraft
import com.javn.carwash.domain.model.WorkerInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WorkerField { NOMBRE, APELLIDOS, TELEFONO, CORREO, CONTRASENA, RFC, CURP, PAGO }

private val RFC_REGEX = Regex("^[A-ZÑ&]{3,4}\\d{6}[A-Z0-9]{3}$")
private val CURP_REGEX = Regex("^[A-Z]{4}\\d{6}[HMX][A-Z]{5}[A-Z0-9]\\d$")

/** Formulario de trabajador: `editingId == null` da de alta; con id edita (sin correo ni contraseña). */
data class WorkerForm(
    val editingId: Int? = null,
    val nombre: String = "",
    val apellidos: String = "",
    val telefono: String = "",
    val correo: String = "",
    val contrasena: String = "",
    val rfc: String = "",
    val curp: String = "",
    val turno: String = "matutino",
    val pagoDia: String = "",
    val errors: Map<WorkerField, String> = emptyMap(),
    val submitting: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = editingId != null
}

data class AdminWorkersUiState(
    val isLoading: Boolean = true,
    val workers: List<WorkerInfo> = emptyList(),
    val error: String? = null,
    val form: WorkerForm? = null,
    val busyId: Int? = null,
    val notice: String? = null,
    val actionError: String? = null,
)

/** Equipo ▸ Trabajadores: alta con todos sus datos, edición, pago por día y activar / desactivar. */
@HiltViewModel
class AdminWorkersViewModel @Inject constructor(
    private val business: BusinessRepository,
    private val admin: AdminRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminWorkersUiState())
    val state: StateFlow<AdminWorkersUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.workers.isEmpty(), error = null) }
        viewModelScope.launch {
            val result = business.getWorkers()
            _state.update {
                it.copy(
                    isLoading = false,
                    workers = result.getOrNull() ?: it.workers,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun dismissMessages() = _state.update { it.copy(notice = null, actionError = null) }

    fun openCreate() = _state.update { it.copy(form = WorkerForm(), notice = null, actionError = null) }

    fun openEdit(w: WorkerInfo) = _state.update {
        it.copy(
            form = WorkerForm(
                editingId = w.id,
                nombre = w.nombre,
                apellidos = w.apellidos,
                telefono = w.telefono.orEmpty(),
                correo = w.correo,
                rfc = w.rfc.orEmpty(),
                curp = w.curp.orEmpty(),
                turno = w.turno ?: "matutino",
                pagoDia = w.pagoDia?.let { p -> if (p % 1.0 == 0.0) p.toInt().toString() else p.toString() }.orEmpty(),
            ),
            notice = null,
            actionError = null,
        )
    }

    fun dismissForm() {
        if (_state.value.form?.submitting == true) return
        _state.update { it.copy(form = null) }
    }

    private fun edit(field: WorkerField?, change: (WorkerForm) -> WorkerForm) = _state.update { s ->
        s.copy(form = s.form?.let { f -> change(f).copy(errors = if (field == null) f.errors else f.errors - field, error = null) })
    }

    fun onNombre(v: String) = edit(WorkerField.NOMBRE) { it.copy(nombre = v.take(40)) }
    fun onApellidos(v: String) = edit(WorkerField.APELLIDOS) { it.copy(apellidos = v.take(50)) }
    fun onTelefono(v: String) = edit(WorkerField.TELEFONO) { it.copy(telefono = v.filter(Char::isDigit).take(10)) }
    fun onCorreo(v: String) = edit(WorkerField.CORREO) { it.copy(correo = v.trim()) }
    fun onContrasena(v: String) = edit(WorkerField.CONTRASENA) { it.copy(contrasena = v) }
    fun onRfc(v: String) = edit(WorkerField.RFC) { it.copy(rfc = v.uppercase().filter { c -> c.isLetterOrDigit() || c == '&' }.take(13)) }
    fun onCurp(v: String) = edit(WorkerField.CURP) { it.copy(curp = v.uppercase().filter(Char::isLetterOrDigit).take(18)) }
    fun onTurno(v: String) = edit(null) { it.copy(turno = v) }
    fun onPago(v: String) = edit(WorkerField.PAGO) { it.copy(pagoDia = v.filter { c -> c.isDigit() || c == '.' }.take(9)) }

    fun submit() {
        val f = _state.value.form ?: return
        if (f.submitting) return
        val pago = f.pagoDia.toDoubleOrNull()
        val errors = buildMap {
            if (!Validators.isName(f.nombre)) put(WorkerField.NOMBRE, "Ingresa el nombre")
            if (!Validators.isName(f.apellidos)) put(WorkerField.APELLIDOS, "Ingresa los apellidos")
            if (!Validators.isPhone(f.telefono)) put(WorkerField.TELEFONO, "10 dígitos")
            if (!f.isEditing) {
                if (!Validators.isEmail(f.correo)) put(WorkerField.CORREO, "Correo inválido")
                if (!Validators.isPassword(f.contrasena)) put(WorkerField.CONTRASENA, "Mínimo 8 caracteres")
            }
            if (!RFC_REGEX.matches(f.rfc)) put(WorkerField.RFC, "Formato: 4 letras + fecha AAMMDD + 3 caracteres (ej. FEAJ900101AB3)")
            if (!CURP_REGEX.matches(f.curp)) put(WorkerField.CURP, "Formato: 4 letras + AAMMDD + H/M + 5 letras + 2 caracteres (ej. FEAJ900101HDFRNS09)")
            if (pago == null || pago < 0) put(WorkerField.PAGO, "Ingresa el pago por día")
        }
        if (errors.isNotEmpty()) {
            _state.update { it.copy(form = f.copy(errors = errors)) }
            return
        }

        val draft = WorkerDraft(
            nombre = f.nombre, apellidos = f.apellidos, telefono = f.telefono, correo = f.correo,
            contrasena = f.contrasena, rfc = f.rfc, curp = f.curp, turno = f.turno, pagoDia = pago ?: 0.0,
        )
        _state.update { it.copy(form = f.copy(submitting = true, error = null)) }
        viewModelScope.launch {
            val result = if (f.editingId == null) business.createWorker(draft) else business.updateWorker(f.editingId, draft)
            if (result.isSuccess) {
                _state.update {
                    it.copy(form = null, notice = if (f.isEditing) "Trabajador actualizado." else "Trabajador dado de alta.")
                }
                load()
            } else {
                _state.update { it.copy(form = it.form?.copy(submitting = false, error = result.exceptionOrNull()?.message)) }
                // Si la cuenta sí se creó (falló solo el pago), se refleja en la lista
                if (f.editingId == null) load()
            }
        }
    }

    fun toggleActive(w: WorkerInfo) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = w.id, notice = null, actionError = null) }
        viewModelScope.launch {
            val result = admin.setActive(w.id, !w.activo)
            _state.update {
                it.copy(
                    busyId = null,
                    notice = if (result.isSuccess) {
                        if (w.activo) "${w.nombreCompleto} quedó inactivo." else "${w.nombreCompleto} volvió a estar activo."
                    } else {
                        null
                    },
                    actionError = result.exceptionOrNull()?.message,
                )
            }
            if (result.isSuccess) load()
        }
    }
}
