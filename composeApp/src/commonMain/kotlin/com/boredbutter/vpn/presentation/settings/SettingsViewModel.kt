package com.boredbutter.vpn.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource
import com.boredbutter.vpn.data.local.wireguard.WireGuardKeyStore
import com.boredbutter.vpn.domain.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsDraft(
    val baseUrl: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val preferredRegionId: String = "",
)

data class SettingsUiState(
    val settings: AppSettings? = null,
    val draft: SettingsDraft = SettingsDraft(),
    val clientPublicKey: String = "",
    val message: String? = null,
)

class SettingsViewModel(
    private val settingsLocalDataSource: AppSettingsLocalDataSource,
    private val wireGuardKeyStore: WireGuardKeyStore,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsLocalDataSource.settingsFlow.collectLatest { settings ->
                _state.update { current ->
                    current.copy(
                        settings = settings,
                        draft = settings.toDraft(),
                    )
                }
            }
        }
        loadKeyPair()
    }

    fun saveChanges(draft: SettingsDraft) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(
                    baseUrl = draft.baseUrl,
                    userId = draft.userId,
                    deviceName = draft.deviceName,
                    preferredRegionId = draft.preferredRegionId,
                )
            }
            _state.update { current ->
                current.copy(
                    message = "Settings saved.",
                )
            }
        }
    }

    fun restoreDefaults() {
        viewModelScope.launch {
            settingsLocalDataSource.resetDefaults()
            _state.update { current ->
                current.copy(
                    message = "Platform defaults restored.",
                )
            }
        }
    }

    fun regenerateKeyPair() {
        viewModelScope.launch {
            val keyPair = wireGuardKeyStore.regenerateKeyPair()
            _state.update { current ->
                current.copy(
                    clientPublicKey = keyPair.publicKeyBase64,
                    message = "New WireGuard keypair generated. Re-provision this device to apply it.",
                )
            }
        }
    }

    private fun loadKeyPair() {
        viewModelScope.launch {
            val keyPair = wireGuardKeyStore.getOrCreateKeyPair()
            _state.update { current ->
                current.copy(clientPublicKey = keyPair.publicKeyBase64)
            }
        }
    }

    private fun clearMessage() {
        _state.update { current ->
            if (current.message == null) current else current.copy(message = null)
        }
    }

    private fun AppSettings.toDraft(): SettingsDraft =
        SettingsDraft(
            baseUrl = baseUrl,
            userId = userId,
            deviceName = deviceName,
            preferredRegionId = preferredRegionId,
        )
}
