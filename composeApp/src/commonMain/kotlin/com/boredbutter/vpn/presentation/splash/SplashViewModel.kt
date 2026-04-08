package com.boredbutter.vpn.presentation.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource
import com.boredbutter.vpn.data.local.wireguard.WireGuardKeyStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SplashUiState(
    val isLoading: Boolean = true,
    val isReady: Boolean = false,
    val errorMessage: String? = null,
)

class SplashViewModel(
    private val settingsLocalDataSource: AppSettingsLocalDataSource,
    private val wireGuardKeyStore: WireGuardKeyStore,
) : ViewModel() {
    private val _state = MutableStateFlow(SplashUiState())
    val state: StateFlow<SplashUiState> = _state.asStateFlow()

    init {
        initialize()
    }

    fun initialize() {
        _state.value = SplashUiState(isLoading = true)
        viewModelScope.launch {
            runCatching {
                settingsLocalDataSource.initializeDefaults()
                wireGuardKeyStore.getOrCreateKeyPair()
            }.onSuccess {
                _state.value = SplashUiState(
                    isLoading = false,
                    isReady = true,
                )
            }.onFailure { error ->
                _state.value = SplashUiState(
                    isLoading = false,
                    errorMessage = error.message ?: "Unable to load app settings.",
                )
            }
        }
    }
}
