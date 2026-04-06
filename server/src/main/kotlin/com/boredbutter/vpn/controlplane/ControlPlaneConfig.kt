package com.boredbutter.vpn.controlplane

import com.boredbutter.vpn.SERVER_PORT

data class ControlPlaneConfig(
    val serviceName: String,
    val controlPlaneBaseUrl: String,
    val defaultDnsServers: List<String>,
    val supportedProtocol: String = VpnDefaults.protocol,
) {
    companion object {
        fun fromEnvironment(): ControlPlaneConfig {
            val defaultBaseUrl = "http://localhost:$SERVER_PORT"
            return ControlPlaneConfig(
                serviceName = System.getenv("VPN_SERVICE_NAME")
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
                    ?: "VPN Control Plane",
                controlPlaneBaseUrl = System.getenv("CONTROL_PLANE_BASE_URL")
                    ?.trim()
                    ?.removeSuffix("/")
                    ?.takeIf(String::isNotEmpty)
                    ?: defaultBaseUrl,
                defaultDnsServers = System.getenv("VPN_DEFAULT_DNS")
                    ?.split(',')
                    ?.map(String::trim)
                    ?.filter(String::isNotEmpty)
                    ?.takeIf { it.isNotEmpty() }
                    ?: listOf("1.1.1.1", "1.0.0.1"),
            )
        }
    }
}
