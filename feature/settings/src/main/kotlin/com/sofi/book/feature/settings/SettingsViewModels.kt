package com.sofi.book.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.LoginUseCase
import com.sofi.book.core.domain.LogoutUseCase
import com.sofi.book.core.domain.ObserveAppearanceUseCase
import com.sofi.book.core.domain.ObserveServerUrlUseCase
import com.sofi.book.core.domain.ObserveSessionUseCase
import com.sofi.book.core.domain.ObserveThemeModeUseCase
import com.sofi.book.core.domain.SetAppearanceUseCase
import com.sofi.book.core.domain.SetServerUrlUseCase
import com.sofi.book.core.domain.SetThemeModeUseCase
import com.sofi.book.core.model.AppAccent
import com.sofi.book.core.model.AppAppearance
import com.sofi.book.core.model.AppBackground
import com.sofi.book.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val authenticated: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    observeSession: ObserveSessionUseCase,
    private val login: LoginUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeSession().collect { authenticated ->
                _state.update { it.copy(authenticated = authenticated) }
            }
        }
    }

    fun onServerUrlChange(value: String) = _state.update { it.copy(serverUrl = value) }

    fun onUsernameChange(value: String) = _state.update { it.copy(username = value) }

    fun onPasswordChange(value: String) = _state.update { it.copy(password = value) }

    fun togglePasswordVisibility() = _state.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val current = _state.value
        if (current.serverUrl.isBlank()) {
            _state.update {
                it.copy(
                    error = AppMessages.text(
                        es = "Introduce la URL del servidor",
                        en = "Enter the server URL",
                    ),
                )
            }
            return
        }
        if (current.username.isBlank() || current.password.isBlank()) {
            _state.update {
                it.copy(
                    error = AppMessages.text(
                        es = "Introduce usuario y contraseña",
                        en = "Enter your username and password",
                    ),
                )
            }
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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appearance: AppAppearance = AppAppearance(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeServerUrl: ObserveServerUrlUseCase,
    private val setServerUrl: SetServerUrlUseCase,
    observeThemeMode: ObserveThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    observeAppearance: ObserveAppearanceUseCase,
    private val setAppearance: SetAppearanceUseCase,
    private val logout: LogoutUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeServerUrl().collect { url -> _state.update { it.copy(serverUrl = url) } }
        }
        viewModelScope.launch {
            observeThemeMode().collect { mode -> _state.update { it.copy(themeMode = mode) } }
        }
        viewModelScope.launch {
            observeAppearance().collect { appearance ->
                _state.update { it.copy(appearance = appearance) }
            }
        }
    }

    fun onThemeModeChange(mode: ThemeMode) {
        viewModelScope.launch { setThemeMode(mode) }
    }

    fun onBackgroundChange(background: AppBackground) {
        viewModelScope.launch {
            setAppearance(_state.value.appearance.copy(background = background))
        }
    }

    fun onAccentChange(accent: AppAccent) {
        viewModelScope.launch {
            setAppearance(_state.value.appearance.copy(accent = accent))
        }
    }

    fun onAutoDarkStartChange(hour: Int) {
        viewModelScope.launch {
            setAppearance(_state.value.appearance.copy(autoDarkStartHour = hour.coerceIn(0, 23)))
        }
    }

    fun onAutoLightStartChange(hour: Int) {
        viewModelScope.launch {
            setAppearance(_state.value.appearance.copy(autoLightStartHour = hour.coerceIn(0, 23)))
        }
    }

    fun onServerUrlChange(value: String) = _state.update { it.copy(serverUrl = value) }

    fun saveServerUrl() {
        if (_state.value.serverUrl.isBlank()) {
            _state.update {
                it.copy(
                    message = AppMessages.text(
                        es = "Introduce la URL del servidor",
                        en = "Enter the server URL",
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(savingServer = true, message = null) }
            setServerUrl(_state.value.serverUrl)
            _state.update {
                it.copy(
                    savingServer = false,
                    message = AppMessages.text(
                        es = "Servidor guardado",
                        en = "Server saved",
                    ),
                )
            }
        }
    }

    fun logout() {
        viewModelScope.launch { logout() }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }
}
