package com.sofi.book.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.GetCurrentUserUseCase
import com.sofi.book.core.domain.LoadDashboardUseCase
import com.sofi.book.core.domain.ObserveConnectivityUseCase
import com.sofi.book.core.domain.ObserveDashboardCacheUseCase
import com.sofi.book.core.domain.SetReadingGoalUseCase
import com.sofi.book.core.model.DashboardData
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val data: DashboardData? = null,
    val userName: String? = null,
    val error: String? = null,
) {
    val offline: Boolean get() = data?.fromLocalCache == true
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val loadDashboard: LoadDashboardUseCase,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val setReadingGoal: SetReadingGoalUseCase,
    observeDashboardCache: ObserveDashboardCacheUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    init {
        // Pinta la última copia guardada al instante, aunque aún no haya red.
        viewModelScope.launch {
            observeDashboardCache().collect { cached ->
                if (cached != null) {
                    _state.update { it.copy(data = cached, loading = false) }
                }
            }
        }
        // Nombre para el saludo de Inicio; si falla, se saluda sin nombre.
        viewModelScope.launch {
            when (val result = getCurrentUser()) {
                is AppResult.Success -> _state.update {
                    it.copy(userName = result.value.displayName ?: result.value.username)
                }
                is AppResult.Failure -> Unit
            }
        }
        // Al recuperar conexión, si estábamos con caché o error, recarga solo.
        viewModelScope.launch {
            observeConnectivity().collect { online ->
                val current = _state.value
                if (online && (current.offline || current.error != null)) {
                    refresh()
                }
            }
        }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true, error = null) }
            when (val result = loadDashboard()) {
                is AppResult.Success -> _state.update {
                    it.copy(loading = false, refreshing = false, data = result.value)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = result.error.userMessage(),
                    )
                }
            }
        }
    }

    /** Guarda la meta anual en BookOrbit y recarga el Inicio. */
    fun updateReadingGoal(goalBooks: Int?) {
        viewModelScope.launch {
            when (val result = setReadingGoal(goalBooks)) {
                is AppResult.Success -> refresh()
                is AppResult.Failure -> _state.update {
                    it.copy(error = result.error.userMessage())
                }
            }
        }
    }
}
