package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.core.Validators
import com.javn.carwash.data.repository.AdminRepository
import com.javn.carwash.domain.model.AdminUser
import com.javn.carwash.domain.model.Role
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UserField { NOMBRE, APELLIDOS, TELEFONO, CORREO, CONTRASENA }

/** Formulario de usuario: `editingId == null` crea; con id edita (solo nombre, apellidos y teléfono, como la web). */
data class UserForm(
    val editingId: Int? = null,
    val nombre: String = "",
    val apellidos: String = "",
    val telefono: String = "",
    val correo: String = "",
    val contrasena: String = "",
    val rol: String = "cliente",
    val rfc: String = "",
    val curp: String = "",
    val turno: String = "matutino",
    val errors: Map<UserField, String> = emptyMap(),
    val submitting: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = editingId != null
}

data class AdminUsersUiState(
    val isLoading: Boolean = true,
    val users: List<AdminUser> = emptyList(),
    val error: String? = null,
    /** "cliente" | "trabajador" | "administrador"; null = todos (filtro del servidor). */
    val roleFilter: String? = null,
    val busyId: Int? = null,
    val actionError: String? = null,
    val notice: String? = null,
    val form: UserForm? = null,
    val removeTarget: AdminUser? = null,
    val removing: Boolean = false,
    val removeError: String? = null,
)

@HiltViewModel
class AdminUsersViewModel @Inject constructor(
    private val admin: AdminRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminUsersUiState())
    val state: StateFlow<AdminUsersUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.users.isEmpty(), error = null) }
        val requested = _state.value.roleFilter
        viewModelScope.launch {
            val result = admin.getUsers(requested)
            _state.update { s ->
                // Si el filtro cambió mientras llegaba la respuesta, esta ya no corresponde.
                if (s.roleFilter != requested) return@update s
                s.copy(
                    isLoading = false,
                    // Los trabajadores se gestionan en la pestaña "Equipo"
                    users = result.getOrNull()?.filter { it.rol != Role.TRABAJADOR } ?: s.users,
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun reset() {
        _state.value = AdminUsersUiState(isLoading = false)
    }

    fun onRoleFilter(role: String?) {
        if (_state.value.roleFilter == role) return
        _state.update { it.copy(roleFilter = role, users = emptyList()) }
        load()
    }

    fun dismissMessages() = _state.update { it.copy(actionError = null, notice = null) }

    // ---- Activar / desactivar ----

    fun toggleActive(user: AdminUser) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = user.id, actionError = null, notice = null) }
        viewModelScope.launch {
            val result = admin.setActive(user.id, !user.activo)
            if (result.isSuccess) {
                _state.update { it.copy(busyId = null, notice = if (user.activo) "Usuario desactivado." else "Usuario activado.") }
                load()
            } else {
                _state.update { it.copy(busyId = null, actionError = result.exceptionOrNull()?.message) }
            }
        }
    }

    // ---- Dar de baja (con confirmación) ----

    fun askRemove(user: AdminUser) = _state.update { it.copy(removeTarget = user, removeError = null, removing = false) }

    fun dismissRemove() {
        if (_state.value.removing) return
        _state.update { it.copy(removeTarget = null, removeError = null) }
    }

    fun confirmRemove() {
        val target = _state.value.removeTarget ?: return
        if (_state.value.removing) return
        _state.update { it.copy(removing = true, removeError = null) }
        viewModelScope.launch {
            val result = admin.removeUser(target.id)
            if (result.isSuccess) {
                _state.update { it.copy(removeTarget = null, removing = false, notice = "Usuario dado de baja.") }
                load()
            } else {
                _state.update { it.copy(removing = false, removeError = result.exceptionOrNull()?.message) }
            }
        }
    }

    // ---- Formulario ----

    fun openCreate() = _state.update { it.copy(form = UserForm(), actionError = null, notice = null) }

    fun openEdit(user: AdminUser) = _state.update {
        it.copy(
            form = UserForm(
                editingId = user.id,
                nombre = user.nombre,
                apellidos = user.apellidos,
                telefono = user.telefono.orEmpty().filter(Char::isDigit).take(10),
                rol = user.rol.name.lowercase(),
            ),
            actionError = null,
            notice = null,
        )
    }

    fun dismissForm() {
        if (_state.value.form?.submitting == true) return
        _state.update { it.copy(form = null) }
    }

    private fun updateForm(change: (UserForm) -> UserForm) = _state.update { s -> s.copy(form = s.form?.let(change)) }

    private fun UserForm.withoutError(field: UserField) = copy(errors = errors - field, error = null)

    fun onNombre(v: String) = updateForm { it.copy(nombre = v.take(40)).withoutError(UserField.NOMBRE) }
    fun onApellidos(v: String) = updateForm { it.copy(apellidos = v.take(50)).withoutError(UserField.APELLIDOS) }
    fun onTelefono(v: String) = updateForm { it.copy(telefono = v.filter(Char::isDigit).take(10)).withoutError(UserField.TELEFONO) }
    fun onCorreo(v: String) = updateForm { it.copy(correo = v.trim()).withoutError(UserField.CORREO) }
    fun onContrasena(v: String) = updateForm { it.copy(contrasena = v).withoutError(UserField.CONTRASENA) }
    fun onRol(v: String) = updateForm { it.copy(rol = v, error = null) }
    fun onRfc(v: String) = updateForm { it.copy(rfc = v.take(13), error = null) }
    fun onCurp(v: String) = updateForm { it.copy(curp = v.take(18), error = null) }
    fun onTurno(v: String) = updateForm { it.copy(turno = v, error = null) }

    fun submitForm() {
        val form = _state.value.form ?: return
        if (form.submitting) return

        val errors = buildMap {
            if (!Validators.isName(form.nombre)) put(UserField.NOMBRE, "Ingresa el nombre")
            if (!Validators.isName(form.apellidos)) put(UserField.APELLIDOS, "Ingresa los apellidos")
            if (!Validators.isPhone(form.telefono)) put(UserField.TELEFONO, "10 dígitos")
            if (!form.isEditing) {
                if (!Validators.isEmail(form.correo)) put(UserField.CORREO, "Correo inválido")
                if (!Validators.isPassword(form.contrasena)) put(UserField.CONTRASENA, "Mínimo 8 caracteres")
            }
        }
        if (errors.isNotEmpty()) {
            updateForm { it.copy(errors = errors) }
            return
        }

        updateForm { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val result = if (form.editingId != null) {
                admin.updateUser(form.editingId, form.nombre, form.apellidos, form.telefono)
            } else {
                admin.createUser(
                    nombre = form.nombre, apellidos = form.apellidos, telefono = form.telefono,
                    correo = form.correo, contrasena = form.contrasena, rol = form.rol,
                    rfc = form.rfc, curp = form.curp, turno = form.turno,
                )
            }
            if (result.isSuccess) {
                _state.update { it.copy(form = null, notice = if (form.isEditing) "Usuario actualizado." else "Usuario creado.") }
                load()
            } else {
                updateForm { it.copy(submitting = false, error = result.exceptionOrNull()?.message) }
            }
        }
    }
}
