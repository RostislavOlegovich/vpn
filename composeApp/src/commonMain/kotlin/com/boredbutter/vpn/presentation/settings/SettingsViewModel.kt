package com.boredbutter.vpn.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource
import com.boredbutter.vpn.domain.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings? = null,
    val message: String? = null,
)

class SettingsViewModel(
    private val settingsLocalDataSource: AppSettingsLocalDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsLocalDataSource.settingsFlow.collectLatest { settings ->
                _state.update { current ->
                    current.copy(settings = settings)
                }
            }
        }
    }

    fun updateBaseUrl(value: String) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(baseUrl = value)
            }
        }
        clearMessage()
    }

    fun updateUserId(value: String) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(userId = value)
            }
        }
        clearMessage()
    }

    fun updateDeviceName(value: String) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(deviceName = value)
            }
        }
        clearMessage()
    }

    fun updateClientPublicKey(value: String) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(clientPublicKey = value)
            }
        }
        clearMessage()
    }

    fun updatePreferredRegion(value: String) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(preferredRegionId = value)
            }
        }
        clearMessage()
    }

    fun restoreDefaults() {
        viewModelScope.launch {
            settingsLocalDataSource.resetDefaults()
            _state.update { current ->
                current.copy(message = "Platform defaults restored.")
            }
        }
    }

    private fun clearMessage() {
        _state.update { current ->
            if (current.message == null) current else current.copy(message = null)
        }
    }
}
