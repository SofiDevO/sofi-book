package com.sofi.book.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.LoginUseCase
import com.sofi.book.core.domain.LogoutUseCase
import com.sofi.book.core.domain.ObserveServerUrlUseCase
import com.sofi.book.core.domain.ObserveSessionUseCase
import com.sofi.book.core.domain.SetServerUrlUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val authenticated: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    observeServerUrl: ObserveServerUrlUseCase,
    observeSession: ObserveSessionUseCase,
    private val login: LoginUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val url = observeServerUrl().first()
            _state.update { it.copy(serverUrl = url) }
        }
        viewModelScope.launch {
            observeSession().collect { authenticated ->
                _state.update { it.copy(authenticated = authenticated) }
            }
        }
    }

    fun onServerUrlChange(value: String) = _state.update { it.copy(serverUrl = value) }

    fun onUsernameChange(value: String) = _state.update { it.copy(username = value) }

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value) }

    fun submit() {
        val current = _state.value
        if (current.username.isBlank() || current.password.isBlank()) {
            _state.update { it.copy(error = "Introduce usuario y contraseña") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = login(current.serverUrl, current.username.trim(), current.password)) {
                is AppResult.Success -> _state.update { it.copy(loading = false, password = "") }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }
}

data class SettingsUiState(
    val serverUrl: String = "",
    val savingServer: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeServerUrl: ObserveServerUrlUseCase,
    private val setServerUrl: SetServerUrlUseCase,
    private val logout: LogoutUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeServerUrl().collect { url -> _state.update { it.copy(serverUrl = url) } }
        }
    }

    fun onServerUrlChange(value: String) = _state.update { it.copy(serverUrl = value) }

    fun saveServerUrl() {
        viewModelScope.launch {
            _state.update { it.copy(savingServer = true, message = null) }
            setServerUrl(_state.value.serverUrl)
            _state.update { it.copy(savingServer = false, message = "Servidor guardado") }
        }
    }

    fun logout() {
        viewModelScope.launch { logout() }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }
}
