package com.javn.carwash.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.core.Validators
import com.javn.carwash.data.repository.AuthRepository
import com.javn.carwash.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProfileField { NOMBRE, APELLIDOS, TELEFONO }

/** Solo los dígitos del teléfono (máx. 10), que es lo que valida la web. */
internal fun User.phoneDigits(): String = telefono.orEmpty().filter { it in '0'..'9' }.take(10)

data class ProfileUiState(
    /** Datos guardados del usuario (la base para detectar cambios); null = aún sin iniciar. */
    val original: User? = null,
    val nombre: String = "",
    val apellidos: String = "",
    val telefono: String = "",
    val errors: Map<ProfileField, String> = emptyMap(),
    val saving: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val hasChanges: Boolean
        get() {
            val base = original ?: return false
            return nombre.trim() != base.nombre ||
                apellidos.trim() != base.apellidos ||
                telefono != base.phoneDigits()
        }
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    /**
     * Rellena el formulario con el usuario de la sesión y luego lo refresca con /auth/me.
     * Si el usuario ya empezó a editar, el refresco no le pisa lo que escribió.
     */
    fun start(user: User) {
        if (_state.value.original != null) return
        _state.value = ProfileUiState(
            original = user,
            nombre = user.nombre,
            apellidos = user.apellidos,
            telefono = user.phoneDigits(),
        )
        viewModelScope.launch {
            val fresh = auth.refreshProfile().getOrNull() ?: return@launch
            _state.update { s ->
                val old = s.original ?: return@update s
                val untouched = s.nombre == old.nombre &&
                    s.apellidos == old.apellidos &&
                    s.telefono == old.phoneDigits()
                if (untouched) {
                    s.copy(
                        original = fresh,
                        nombre = fresh.nombre,
                        apellidos = fresh.apellidos,
                        telefono = fresh.phoneDigits(),
                    )
                } else {
                    s.copy(original = fresh)
                }
            }
        }
    }

    fun onChange(field: ProfileField, raw: String) {
        // El teléfono solo admite dígitos (máx. 10), como en el registro.
        val value = if (field == ProfileField.TELEFONO) raw.filter { it in '0'..'9' }.take(10) else raw
        _state.update { s ->
            val updated = when (field) {
                ProfileField.NOMBRE -> s.copy(nombre = value)
                ProfileField.APELLIDOS -> s.copy(apellidos = value)
                ProfileField.TELEFONO -> s.copy(telefono = value)
            }
            updated.copy(errors = s.errors - field, message = null, error = null)
        }
    }

    fun save() {
        val current = _state.value
        if (current.saving || current.original == null) return

        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors, message = null) }
            return
        }
        if (!current.hasChanges) {
            _state.update { it.copy(message = "No hay cambios que guardar", error = null) }
            return
        }

        _state.update { it.copy(saving = true, error = null, message = null, errors = emptyMap()) }
        viewModelScope.launch {
            val result = auth.updateProfile(
                nombre = current.nombre.trim(),
                apellidos = current.apellidos.trim(),
                telefono = current.telefono,
            )
            result.fold(
                onSuccess = { updated ->
                    _state.update {
                        it.copy(
                            saving = false,
                            original = updated,
                            nombre = updated.nombre,
                            apellidos = updated.apellidos,
                            telefono = updated.phoneDigits(),
                            message = "Perfil actualizado",
                        )
                    }
                },
                onFailure = { e -> _state.update { it.copy(saving = false, error = e.message) } },
            )
        }
    }

    private fun validate(s: ProfileUiState): Map<ProfileField, String> = buildMap {
        if (!Validators.isName(s.nombre)) put(ProfileField.NOMBRE, "Nombre requerido")
        if (!Validators.isName(s.apellidos)) put(ProfileField.APELLIDOS, "Apellidos requeridos")
        if (!Validators.isPhone(s.telefono)) put(ProfileField.TELEFONO, "Debe tener 10 dígitos")
    }
}
