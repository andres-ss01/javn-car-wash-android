package com.javn.carwash.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.AdminRepository
import com.javn.carwash.data.repository.ScheduleRepository
import com.javn.carwash.domain.model.DashboardStats
import com.javn.carwash.domain.model.TodayPanel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminDashboardUiState(
    val isLoading: Boolean = true,
    val stats: DashboardStats? = null,
    /** Fase 10: clima y personal de hoy; null si la API aún no lo tiene o falló (la tarjeta sigue saludando). */
    val today: TodayPanel? = null,
    val todayError: String? = null,
)

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val admin: AdminRepository,
    private val schedule: ScheduleRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminDashboardUiState())
    val state: StateFlow<AdminDashboardUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val stats = async { admin.getStats(LocalDate.now()) }
            val today = async { schedule.getToday() }
            val todayResult = today.await()
            _state.update {
                it.copy(
                    isLoading = false,
                    stats = stats.await(),
                    today = todayResult.getOrNull(),
                    todayError = todayResult.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun reset() {
        _state.value = AdminDashboardUiState(isLoading = false)
    }
}
