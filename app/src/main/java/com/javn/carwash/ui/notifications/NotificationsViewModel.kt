package com.javn.carwash.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.NotificationRepository
import com.javn.carwash.domain.model.AppNotification
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Cada cuánto se consulta el contador de no leídas (30 s, como la campana de la web). */
private const val POLL_INTERVAL_MS = 30_000L

data class NotificationsUiState(
    val unread: Int = 0,
    val items: List<AppNotification> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val marking: Boolean = false,
    /** Error al marcar como leída(s); la lista se queda como estaba. */
    val actionError: String? = null,
)

/**
 * Se crea una sola vez en AppRoot y se comparte con la pantalla de notificaciones,
 * para que el contador de la campana y la lista siempre coincidan.
 */
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationsUiState())
    val state: StateFlow<NotificationsUiState> = _state.asStateFlow()

    /**
     * Actualiza el contador cada 30 s. AppRoot lo ejecuta dentro de repeatOnLifecycle(STARTED),
     * así solo corre con la app visible (igual que `!document.hidden` en la web).
     * Los fallos de red se ignoran en silencio.
     */
    suspend fun pollUnread() {
        while (true) {
            repository.getUnreadCount().getOrNull()?.let { count ->
                _state.update { it.copy(unread = count) }
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    /** Sin sesión: se descarta todo para no dejar notificaciones de otro usuario en memoria. */
    fun reset() {
        _state.value = NotificationsUiState()
    }

    /** La pantalla lo llama al abrirse. */
    fun load() {
        _state.update { it.copy(isLoading = true, error = null, actionError = null) }
        viewModelScope.launch {
            val result = repository.getNotifications()
            _state.update { s ->
                val items = result.getOrNull()
                s.copy(
                    isLoading = false,
                    items = items ?: s.items,
                    error = result.exceptionOrNull()?.message,
                    unread = items?.count { !it.leida } ?: s.unread,
                )
            }
        }
    }

    /** Marca una como leída (se actualiza al instante y se revierte si el servidor falla). */
    fun markRead(notification: AppNotification) {
        if (notification.leida) return
        _state.update { s ->
            s.copy(
                items = s.items.map { if (it.id == notification.id) it.copy(leida = true) else it },
                unread = (s.unread - 1).coerceAtLeast(0),
                actionError = null,
            )
        }
        viewModelScope.launch {
            val result = repository.markRead(notification.id)
            if (result.isFailure) {
                _state.update { s ->
                    s.copy(
                        items = s.items.map { if (it.id == notification.id) it.copy(leida = false) else it },
                        unread = s.unread + 1,
                        actionError = result.exceptionOrNull()?.message,
                    )
                }
            }
        }
    }

    fun markAllRead() {
        val current = _state.value
        if (current.marking || (current.unread == 0 && current.items.none { !it.leida })) return

        _state.update { it.copy(marking = true, actionError = null) }
        viewModelScope.launch {
            val result = repository.markAllRead()
            if (result.isSuccess) {
                _state.update { s ->
                    s.copy(marking = false, unread = 0, items = s.items.map { it.copy(leida = true) })
                }
            } else {
                _state.update { it.copy(marking = false, actionError = result.exceptionOrNull()?.message) }
            }
        }
    }
}
