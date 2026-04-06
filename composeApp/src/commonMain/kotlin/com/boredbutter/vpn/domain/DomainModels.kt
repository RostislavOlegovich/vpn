package com.boredbutter.vpn.domain

import com.boredbutter.vpn.controlplane.ClientDeviceStatus
import com.boredbutter.vpn.controlplane.DevicePlatform

data class AppSettings(
    val baseUrl: String,
    val userId: String,
    val deviceName: String,
    val clientPublicKey: String,
    val preferredRegionId: String,
    val devicePlatform: DevicePlatform,
    val platformLabel: String,
) {
    fun normalizedBaseUrl(): String = baseUrl.trim().trimEnd('/')

    fun normalizedUserId(): String = userId.trim()

    fun normalizedDeviceName(): String = deviceName.trim()

    fun normalizedPublicKey(): String = clientPublicKey.trim()

    fun preferredRegionOrNull(): String? = preferredRegionId.trim().ifBlank { null }
}

data class DashboardData(
    val profile: UserProfile,
    val status: VpnStatus,
    val regions: List<VpnRegion>,
)

data class UserProfile(
    val userId: String,
    val displayName: String,
    val planName: String,
    val vpnEnabled: Boolean,
)

data class VpnStatus(
    val userId: String,
    val activeDevices: Int,
    val devices: List<VpnDevice>,
)

data class VpnRegion(
    val id: String,
    val displayName: String,
    val nodeCount: Int,
    val available: Boolean,
)

data class VpnDevice(
    val id: String,
    val name: String,
    val platform: DevicePlatform,
    val status: ClientDeviceStatus,
    val preferredRegion: String?,
    val assignedNodeId: String?,
    val assignedRegion: String?,
    val assignedPeerId: String?,
    val lastProvisionedAtIso: String?,
)

data class ProvisionedConfig(
    val peerId: String,
    val nodeId: String,
    val regionId: String,
    val endpoint: String,
    val clientAddress: String,
    val serverPublicKey: String,
    val dnsServers: List<String>,
    val allowedIps: List<String>,
    val keepaliveSeconds: Int,
    val clientConfigTemplate: String,
)
