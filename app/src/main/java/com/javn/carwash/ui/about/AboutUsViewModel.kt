package com.javn.carwash.ui.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.javn.carwash.data.repository.BusinessRepository
import com.javn.carwash.domain.model.AboutUs
import com.javn.carwash.domain.model.AboutValue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AboutUsUiState(
    val isLoading: Boolean = true,
    val about: AboutUs? = null,
    val error: String? = null,
    /** Copia que edita el administrador. */
    val draft: AboutUs? = null,
    val saving: Boolean = false,
    val notice: String? = null,
    val saveError: String? = null,
)

/** "Sobre nosotros": lo leen los clientes y lo edita el administrador. */
@HiltViewModel
class AboutUsViewModel @Inject constructor(
    private val business: BusinessRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AboutUsUiState())
    val state: StateFlow<AboutUsUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(isLoading = it.about == null, error = null) }
        viewModelScope.launch {
            val r = business.getAboutUs()
            _state.update {
                val about = r.getOrNull()
                it.copy(
                    isLoading = false,
                    about = about ?: it.about,
                    draft = it.draft ?: about,
                    error = r.exceptionOrNull()?.message,
                )
            }
        }
    }

    private fun edit(change: (AboutUs) -> AboutUs) =
        _state.update { s -> s.copy(draft = s.draft?.let(change), notice = null, saveError = null) }

    fun onIntro(v: String) = edit { it.copy(introduccion = v.take(1000)) }
    fun onMision(v: String) = edit { it.copy(mision = v.take(500)) }
    fun onVision(v: String) = edit { it.copy(vision = v.take(500)) }
    fun onValueTitle(i: Int, v: String) = edit { a ->
        a.copy(valores = a.valores.mapIndexed { j, x -> if (j == i) x.copy(titulo = v.take(40)) else x })
    }
    fun onValueText(i: Int, v: String) = edit { a ->
        a.copy(valores = a.valores.mapIndexed { j, x -> if (j == i) x.copy(texto = v.take(200)) else x })
    }
    fun addValue() = edit { it.copy(valores = (it.valores + AboutValue("", "")).take(10)) }
    fun removeValue(i: Int) = edit { a -> a.copy(valores = a.valores.filterIndexed { j, _ -> j != i }) }

    fun save() {
        val d = _state.value.draft ?: return
        if (_state.value.saving) return
        if (d.introduccion.isBlank()) {
            _state.update { it.copy(saveError = "Escribe al menos la introducción.") }
            return
        }
        _state.update { it.copy(saving = true, notice = null, saveError = null) }
        viewModelScope.launch {
            val r = business.saveAboutUs(d)
            _state.update {
                it.copy(
                    saving = false,
                    about = if (r.isSuccess) d else it.about,
                    notice = if (r.isSuccess) "Guardado: los clientes ya ven el nuevo texto." else null,
                    saveError = r.exceptionOrNull()?.message,
                )
            }
        }
    }
}
