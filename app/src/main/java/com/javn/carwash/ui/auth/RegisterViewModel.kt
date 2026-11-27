package com.javn.carwash.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.core.Validators
import com.javn.carwash.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RegisterField { NOMBRE, APELLIDOS, TELEFONO, CORREO, CONTRASENA }

data class RegisterUiState(
    val nombre: String = "",
    val apellidos: String = "",
    val telefono: String = "",
    val correo: String = "",
    val contrasena: String = "",
    val showPassword: Boolean = false,
    val errors: Map<RegisterField, String> = emptyMap(),
    val generalError: String? = null,
    val isLoading: Boolean = false,
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    private val _registered = Channel<Unit>(Channel.BUFFERED)
    val registered = _registered.receiveAsFlow()

    fun onChange(field: RegisterField, raw: String) {
        // El teléfono solo admite dígitos (máx. 10), como en la web.
        val value = if (field == RegisterField.TELEFONO) raw.filter { it in '0'..'9' }.take(10) else raw
        _state.update { s ->
            val updated = when (field) {
                RegisterField.NOMBRE -> s.copy(nombre = value)
                RegisterField.APELLIDOS -> s.copy(apellidos = value)
                RegisterField.TELEFONO -> s.copy(telefono = value)
                RegisterField.CORREO -> s.copy(correo = value)
                RegisterField.CONTRASENA -> s.copy(contrasena = value)
            }
            // Si el campo ya era inválido y ahora es válido, se quita su error.
            if (field in s.errors && validate(updated)[field] == null) {
                updated.copy(errors = s.errors - field, generalError = null)
            } else {
                updated.copy(generalError = null)
            }
        }
    }

    fun onShowPasswordChange(show: Boolean) = _state.update { it.copy(showPassword = show) }

    fun submit() {
        val current = _state.value
        if (current.isLoading) return

        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }

        _state.update { it.copy(isLoading = true, generalError = null, errors = emptyMap()) }
        viewModelScope.launch {
            val result = auth.register(
                nombre = current.nombre.trim(),
                apellidos = current.apellidos.trim(),
                telefono = current.telefono.trim(),
                correo = current.correo.trim(),
                contrasena = current.contrasena.trim(),
            )
            if (result.isSuccess) {
                _state.update { it.copy(isLoading = false) }
                _registered.send(Unit)
            } else {
                _state.update {
                    it.copy(isLoading = false, generalError = result.exceptionOrNull()?.message)
                }
            }
        }
    }

    private fun validate(s: RegisterUiState): Map<RegisterField, String> = buildMap {
        if (!Validators.isName(s.nombre)) put(RegisterField.NOMBRE, "Nombre requerido")
        if (!Validators.isName(s.apellidos)) put(RegisterField.APELLIDOS, "Apellidos requeridos")
        if (!Validators.isPhone(s.telefono.trim())) put(RegisterField.TELEFONO, "Debe tener 10 dígitos")
        if (!Validators.isEmail(s.correo)) put(RegisterField.CORREO, "Correo inválido")
        if (!Validators.isPassword(s.contrasena.trim())) put(RegisterField.CONTRASENA, "Mínimo 8 caracteres")
    }
}
