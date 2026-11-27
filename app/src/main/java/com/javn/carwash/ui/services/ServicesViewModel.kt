package com.javn.carwash.ui.services

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.CatalogRepository
import com.javn.carwash.domain.model.Service
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado compartido por las pantallas que muestran el catálogo (Inicio y Servicios). */
data class CatalogUiState(
    val isLoading: Boolean = true,
    val services: List<Service> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class ServicesViewModel @Inject constructor(
    private val catalog: CatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load(forceRefresh: Boolean = false) {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = catalog.getServices(forceRefresh)
            _state.update {
                CatalogUiState(
                    isLoading = false,
                    services = result.getOrNull().orEmpty(),
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }
}
