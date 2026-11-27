package com.javn.carwash.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.AuthRepository
import com.javn.carwash.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Estado de la sesión.
 *   loaded = false mientras se lee la sesión guardada (al abrir la app); así no se muestra
 *   el inicio de sesión un instante a quien ya tiene sesión.
 */
data class SessionState(val loaded: Boolean = false, val user: User? = null)

/** Sesión global: la comparten la barra superior, Inicio y las pantallas protegidas. */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    val session: StateFlow<SessionState> = auth.user
        .map { SessionState(loaded = true, user = it) }
        .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = SessionState())

    fun logout() {
        viewModelScope.launch { auth.logout() }
    }
}
