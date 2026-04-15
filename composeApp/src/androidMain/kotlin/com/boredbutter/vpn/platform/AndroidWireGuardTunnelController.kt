package com.boredbutter.vpn.platform

import android.content.Context
import android.net.VpnService
import com.boredbutter.vpn.domain.ProvisionedConfig
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AndroidWireGuardTunnelController(
    context: Context,
    private val permissionCoordinator: AndroidVpnPermissionCoordinator,
) : NativeVpnTunnelController {
    private val appContext = context.applicationContext
    private val backend by lazy { GoBackend(appContext) }
    private val backendMutex = Mutex()
    private val managedTunnel = ManagedTunnel()
    private val _status = MutableStateFlow(
        NativeVpnTunnelStatus(
            state = NativeVpnTunnelState.Disconnected,
            detail = "Provision a profile, then connect directly in the app.",
        )
    )

    override val status: StateFlow<NativeVpnTunnelStatus> = _status.asStateFlow()

    override suspend fun refresh() {
        runCatching {
            withContext(Dispatchers.IO) {
                backendMutex.withLock {
                    backend.getState(managedTunnel)
                }
            }
        }.onSuccess { state ->
            _status.value = state.toStatus()
        }.onFailure { error ->
            _status.value = NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Error,
                detail = error.message ?: "Unable to inspect the Android tunnel state.",
            )
        }
    }

    override suspend fun connect(config: ProvisionedConfig) {
        _status.value = NativeVpnTunnelStatus(
            state = NativeVpnTunnelState.Connecting,
            detail = "Preparing WireGuard tunnel for ${config.regionId}.",
        )

        val permissionIntent = VpnService.prepare(appContext)
        if (permissionIntent != null) {
            _status.value = NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.RequestingPermission,
                detail = "Android VPN permission is required before the tunnel can start.",
            )
            val granted = permissionCoordinator.requestPermission(permissionIntent)
            if (!granted) {
                _status.value = NativeVpnTunnelStatus(
                    state = NativeVpnTunnelState.Disconnected,
                    detail = "VPN permission was denied. Try Connect again and allow the system dialog.",
                )
                return
            }
            _status.value = NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Connecting,
                detail = "Starting WireGuard tunnel for ${config.regionId}.",
            )
        }

        runCatching {
            val parsedConfig = parseConfig(config.clientConfigTemplate)
            withContext(Dispatchers.IO) {
                backendMutex.withLock {
                    backend.setState(
                        managedTunnel,
                        Tunnel.State.UP,
                        parsedConfig,
                    )
                }
            }
        }.onSuccess { state ->
            _status.value = state.toStatus(config.regionId)
        }.onFailure { error ->
            _status.value = NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Error,
                detail = error.message ?: "Unable to start the WireGuard tunnel on Android.",
            )
        }
    }

    override suspend fun disconnect() {
        _status.value = NativeVpnTunnelStatus(
            state = NativeVpnTunnelState.Disconnecting,
            detail = "Stopping the Android WireGuard tunnel.",
        )

        runCatching {
            withContext(Dispatchers.IO) {
                backendMutex.withLock {
                    backend.setState(
                        managedTunnel,
                        Tunnel.State.DOWN,
                        null,
                    )
                }
            }
        }.onSuccess { state ->
            _status.value = state.toStatus()
        }.onFailure { error ->
            _status.value = NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Error,
                detail = error.message ?: "Unable to stop the WireGuard tunnel on Android.",
            )
        }
    }

    private fun parseConfig(configText: String): Config =
        BufferedReader(StringReader(configText)).use(Config::parse)

    private fun Tunnel.State.toStatus(regionId: String? = null): NativeVpnTunnelStatus =
        when (this) {
            Tunnel.State.UP -> NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Connected,
                detail = buildString {
                    append("Android WireGuard tunnel is active")
                    if (!regionId.isNullOrBlank()) {
                        append(" for ")
                        append(regionId)
                    }
                    append(".")
                },
            )

            Tunnel.State.DOWN -> NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Disconnected,
                detail = "Android WireGuard tunnel is stopped.",
            )

            Tunnel.State.TOGGLE -> NativeVpnTunnelStatus(
                state = NativeVpnTunnelState.Connecting,
                detail = "Android WireGuard tunnel is updating.",
            )
        }

    private inner class ManagedTunnel : Tunnel {
        override fun getName(): String = TUNNEL_NAME

        override fun onStateChange(newState: Tunnel.State) {
            _status.value = newState.toStatus()
        }
    }

    private companion object {
        const val TUNNEL_NAME = "vpn"
    }
}
