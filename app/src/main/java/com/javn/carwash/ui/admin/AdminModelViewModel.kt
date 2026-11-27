package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.ModelRepository
import com.javn.carwash.domain.model.ModelStatus
import com.javn.carwash.domain.model.TrainResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminModelUiState(
    val isLoading: Boolean = true,
    val status: ModelStatus? = null,
    val error: String? = null,
    val training: Boolean = false,
    /** Resultado del último "Reentrenar" (se muestra arriba hasta que se cierra). */
    val lastTrain: TrainResult? = null,
    val actionError: String? = null,
    val confirmDeactivate: Boolean = false,
    val deactivating: Boolean = false,
    val notice: String? = null,
)

/** Modelo de demanda (machine learning): qué se usa, qué aprendió, reentrenar y volver a las reglas. */
@HiltViewModel
class AdminModelViewModel @Inject constructor(
    private val repo: ModelRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminModelUiState())
    val state: StateFlow<AdminModelUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.status == null, error = null) }
        viewModelScope.launch {
            val r = repo.getStatus()
            _state.update {
                it.copy(isLoading = false, status = r.getOrNull() ?: it.status, error = r.exceptionOrNull()?.message)
            }
        }
    }

    fun train() {
        if (_state.value.training) return
        _state.update { it.copy(training = true, actionError = null, notice = null, lastTrain = null) }
        viewModelScope.launch {
            val r = repo.train()
            _state.update { it.copy(training = false, lastTrain = r.getOrNull(), actionError = r.exceptionOrNull()?.message) }
            if (r.isSuccess) load()
        }
    }

    fun askDeactivate() = _state.update { it.copy(confirmDeactivate = true, actionError = null) }
    fun dismissDeactivate() = _state.update { if (it.deactivating) it else it.copy(confirmDeactivate = false) }

    fun deactivate() {
        if (_state.value.deactivating) return
        _state.update { it.copy(deactivating = true) }
        viewModelScope.launch {
            val r = repo.deactivate()
            _state.update {
                it.copy(
                    deactivating = false,
                    confirmDeactivate = false,
                    notice = if (r.isSuccess) "Listo: las predicciones vuelven a hacerse con las reglas." else null,
                    actionError = r.exceptionOrNull()?.message,
                )
            }
            if (r.isSuccess) load()
        }
    }

    fun dismissMessages() = _state.update { it.copy(notice = null, actionError = null, lastTrain = null) }
}
