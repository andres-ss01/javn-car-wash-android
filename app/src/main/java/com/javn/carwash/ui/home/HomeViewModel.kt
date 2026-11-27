package com.javn.carwash.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.CatalogRepository
import com.javn.carwash.ui.services.CatalogUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalog: CatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            // Inicio solo muestra los primeros servicios (la web usa limit: 3).
            val result = catalog.getServices()
            _state.update {
                CatalogUiState(
                    isLoading = false,
                    services = result.getOrNull().orEmpty().take(FEATURED_COUNT),
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    private companion object {
        const val FEATURED_COUNT = 3
    }
}
