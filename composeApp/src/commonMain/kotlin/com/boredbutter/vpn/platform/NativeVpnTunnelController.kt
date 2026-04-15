package com.boredbutter.vpn.platform

import com.boredbutter.vpn.domain.ProvisionedConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NativeVpnTunnelState {
    Unsupported,
    Disconnected,
    RequestingPermission,
    Connecting,
    Connected,
    Disconnecting,
    Error,
}

data class NativeVpnTunnelStatus(
    val state: NativeVpnTunnelState = NativeVpnTunnelState.Unsupported,
    val detail: String = "Native tunnel control is not available on this platform yet.",
) {
    val isBusy: Boolean
        get() = state == NativeVpnTunnelState.RequestingPermission ||
            state == NativeVpnTunnelState.Connecting ||
            state == NativeVpnTunnelState.Disconnecting
}

interface NativeVpnTunnelController {
    val status: StateFlow<NativeVpnTunnelStatus>

    suspend fun refresh()

    suspend fun connect(config: ProvisionedConfig)

    suspend fun disconnect()
}

class UnsupportedNativeVpnTunnelController(
    detail: String,
) : NativeVpnTunnelController {
    private val _status = MutableStateFlow(
        NativeVpnTunnelStatus(
            state = NativeVpnTunnelState.Unsupported,
            detail = detail,
        )
    )

    override val status: StateFlow<NativeVpnTunnelStatus> = _status.asStateFlow()

    override suspend fun refresh() = Unit

    override suspend fun connect(config: ProvisionedConfig) {
        _status.value = NativeVpnTunnelStatus(
            state = NativeVpnTunnelState.Unsupported,
            detail = "Native tunnel control is not available on this platform yet.",
        )
    }

    override suspend fun disconnect() {
        _status.value = NativeVpnTunnelStatus(
            state = NativeVpnTunnelState.Unsupported,
            detail = "Native tunnel control is not available on this platform yet.",
        )
    }
}
