package com.boredbutter.vpn.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource
import com.boredbutter.vpn.domain.AppSettings
import com.boredbutter.vpn.domain.DashboardData
import com.boredbutter.vpn.platform.NativeVpnTunnelController
import com.boredbutter.vpn.platform.NativeVpnTunnelStatus
import com.boredbutter.vpn.domain.ProvisionedConfig
import com.boredbutter.vpn.domain.VpnRepository
import com.boredbutter.vpn.platform.WireGuardConfigExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val settings: AppSettings? = null,
    val dashboard: DashboardData? = null,
    val provisionedConfig: ProvisionedConfig? = null,
    val isLoading: Boolean = false,
    val isRegistering: Boolean = false,
    val isProvisioning: Boolean = false,
    val actionDeviceId: String? = null,
    val tunnelStatus: NativeVpnTunnelStatus = NativeVpnTunnelStatus(),
    val message: String? = null,
    val errorMessage: String? = null,
)

class HomeViewModel(
    private val repository: VpnRepository,
    private val settingsLocalDataSource: AppSettingsLocalDataSource,
    private val nativeVpnTunnelController: NativeVpnTunnelController,
    private val wireGuardConfigExporter: WireGuardConfigExporter,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        observeSettings()
        observeTunnelStatus()
        refreshTunnel()
        refresh()
    }

    fun refresh() {
        _state.update { current ->
            current.copy(isLoading = true, errorMessage = null, message = null)
        }
        viewModelScope.launch {
            runCatching {
                val settings = settingsLocalDataSource.getSettings()
                repository.loadDashboard(settings)
            }.onSuccess { dashboard ->
                val settings = settingsLocalDataSource.getSettings()
                if (settings.preferredRegionId.isBlank()) {
                    dashboard.regions.firstOrNull()?.id?.let { firstRegion ->
                        settingsLocalDataSource.update { current ->
                            current.copy(preferredRegionId = firstRegion)
                        }
                    }
                }
                _state.update { current ->
                    current.copy(
                        dashboard = dashboard,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to load control plane data.",
                    )
                }
            }
        }
    }

    fun connectTunnel() {
        val config = state.value.provisionedConfig
        if (config == null) {
            _state.update { current ->
                current.copy(
                    errorMessage = "Provision a WireGuard profile before connecting natively on Android.",
                    message = null,
                )
            }
            return
        }

        _state.update { current ->
            current.copy(errorMessage = null, message = null)
        }
        viewModelScope.launch {
            runCatching {
                nativeVpnTunnelController.connect(config)
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        errorMessage = error.message ?: "Unable to start the native VPN tunnel.",
                    )
                }
            }
        }
    }

    fun disconnectTunnel() {
        _state.update { current ->
            current.copy(errorMessage = null, message = null)
        }
        viewModelScope.launch {
            runCatching {
                nativeVpnTunnelController.disconnect()
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        errorMessage = error.message ?: "Unable to stop the native VPN tunnel.",
                    )
                }
            }
        }
    }

    fun registerDevice() {
        _state.update { current ->
            current.copy(isRegistering = true, errorMessage = null, message = null)
        }
        viewModelScope.launch {
            runCatching {
                val settings = settingsLocalDataSource.getSettings()
                repository.registerDevice(settings)
                repository.loadDashboard(settingsLocalDataSource.getSettings())
            }.onSuccess { dashboard ->
                _state.update { current ->
                    current.copy(
                        dashboard = dashboard,
                        isRegistering = false,
                        message = "Device registered.",
                    )
                }
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        isRegistering = false,
                        errorMessage = error.message ?: "Device registration failed.",
                    )
                }
            }
        }
    }

    fun provisionConfig() {
        _state.update { current ->
            current.copy(isProvisioning = true, errorMessage = null, message = null)
        }
        viewModelScope.launch {
            runCatching {
                val settings = settingsLocalDataSource.getSettings()
                val config = repository.provision(settings)
                val dashboard = repository.loadDashboard(settingsLocalDataSource.getSettings())
                config to dashboard
            }.onSuccess { (config, dashboard) ->
                _state.update { current ->
                    current.copy(
                        dashboard = dashboard,
                        provisionedConfig = config,
                        isProvisioning = false,
                        message = "WireGuard config is ready.",
                    )
                }
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        isProvisioning = false,
                        errorMessage = error.message ?: "Provisioning failed.",
                    )
                }
            }
        }
    }

    fun revokeDevice(deviceId: String) {
        _state.update { current ->
            current.copy(actionDeviceId = deviceId, errorMessage = null, message = null)
        }
        viewModelScope.launch {
            runCatching {
                val settings = settingsLocalDataSource.getSettings()
                repository.revokeDevice(settings, deviceId)
                repository.loadDashboard(settingsLocalDataSource.getSettings())
            }.onSuccess { dashboard ->
                _state.update { current ->
                    current.copy(
                        dashboard = dashboard,
                        actionDeviceId = null,
                        message = "Device revoked.",
                    )
                }
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        actionDeviceId = null,
                        errorMessage = error.message ?: "Unable to revoke device.",
                    )
                }
            }
        }
    }

    fun copyProvisionedConfig() {
        val config = state.value.provisionedConfig ?: return
        wireGuardConfigExporter.copyConfig(
            label = "wireguard-${config.regionId}",
            configText = config.clientConfigTemplate,
        )
        _state.update { current ->
            current.copy(
                message = "Config copied to the clipboard for inspection or manual use.",
                errorMessage = null,
            )
        }
    }

    fun exportProvisionedConfig() {
        val config = state.value.provisionedConfig ?: return
        runCatching {
            wireGuardConfigExporter.exportConfig(
                label = "wireguard-${config.regionId}",
                configText = config.clientConfigTemplate,
            )
        }.onSuccess { message ->
            _state.update { current ->
                current.copy(
                    message = message,
                    errorMessage = null,
                )
            }
        }.onFailure { error ->
            _state.update { current ->
                current.copy(
                    message = null,
                    errorMessage = error.message ?: "Unable to export the WireGuard config.",
                )
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsLocalDataSource.settingsFlow.collectLatest { settings ->
                _state.update { current ->
                    current.copy(settings = settings)
                }
            }
        }
    }

    private fun observeTunnelStatus() {
        viewModelScope.launch {
            nativeVpnTunnelController.status.collectLatest { status ->
                _state.update { current ->
                    current.copy(tunnelStatus = status)
                }
            }
        }
    }

    private fun refreshTunnel() {
        viewModelScope.launch {
            nativeVpnTunnelController.refresh()
        }
    }
}
