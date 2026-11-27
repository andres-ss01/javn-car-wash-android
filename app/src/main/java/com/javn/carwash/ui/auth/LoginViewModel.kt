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

data class LoginUiState(
    val correo: String = "",
    val contrasena: String = "",
    val showPassword: Boolean = false,
    val correoError: String? = null,
    val contrasenaError: String? = null,
    val generalMessage: String? = null,
    val isLoading: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    // Evento de una sola vez: "sesión iniciada" (la pantalla navega al inicio).
    private val _loggedIn = Channel<Unit>(Channel.BUFFERED)
    val loggedIn = _loggedIn.receiveAsFlow()

    fun onCorreoChange(value: String) =
        _state.update { it.copy(correo = value, correoError = null, generalMessage = null) }

    fun onContrasenaChange(value: String) =
        _state.update { it.copy(contrasena = value, contrasenaError = null, generalMessage = null) }

    fun onShowPasswordChange(show: Boolean) = _state.update { it.copy(showPassword = show) }

    fun onForgotPassword() = _state.update {
        it.copy(generalMessage = "Pide a un administrador que restablezca tu contraseña.")
    }

    fun submit() {
        val current = _state.value
        if (current.isLoading) return

        val correoError = if (Validators.isEmail(current.correo)) null else "Correo inválido"
        val contrasenaError = if (current.contrasena.isEmpty()) "Ingresa tu contraseña" else null
        if (correoError != null || contrasenaError != null) {
            _state.update { it.copy(correoError = correoError, contrasenaError = contrasenaError) }
            return
        }

        _state.update { it.copy(isLoading = true, generalMessage = null) }
        viewModelScope.launch {
            val result = auth.login(current.correo.trim(), current.contrasena)
            if (result.isSuccess) {
                _state.update { it.copy(isLoading = false) }
                _loggedIn.send(Unit)
            } else {
                _state.update {
                    it.copy(isLoading = false, generalMessage = result.exceptionOrNull()?.message)
                }
            }
        }
    }
}
