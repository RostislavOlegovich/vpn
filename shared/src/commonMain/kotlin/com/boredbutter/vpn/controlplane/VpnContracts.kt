package com.boredbutter.vpn.controlplane

import kotlinx.serialization.Serializable

object VpnDefaults {
    const val protocol = "wireguard"
    const val interfaceName = "wg0"
    const val port = 51820
    const val subnetCidr = "10.80.0.0/24"
    const val keepaliveSeconds = 25
}

@Serializable
enum class ApiAudience {
    SYSTEM,
    CLIENT,
    ADMIN,
    NODE,
}

@Serializable
data class ErrorResponse(
    val message: String,
)

@Serializable
data class ServerHealthResponse(
    val status: String,
    val service: String,
    val supportedProtocol: String,
    val registeredNodes: Int,
    val provisionedPeers: Int,
)

@Serializable
data class ApiRouteDescriptor(
    val audience: ApiAudience,
    val method: String,
    val path: String,
    val description: String,
)

@Serializable
data class ControlPlaneOverviewResponse(
    val service: String,
    val role: String,
    val recommendedDeployment: String,
    val supportedProtocol: String,
    val routes: List<ApiRouteDescriptor>,
)

@Serializable
enum class VpnNodeStatus {
    ACTIVE,
    DRAINING,
    OFFLINE,
}

@Serializable
enum class DevicePlatform {
    ANDROID,
    IOS,
    MACOS,
    WINDOWS,
    LINUX,
    UNKNOWN,
}

@Serializable
enum class ClientDeviceStatus {
    REGISTERED,
    PROVISIONED,
    REVOKED,
}

@Serializable
data class VpnNodeRegistrationRequest(
    val nodeName: String,
    val region: String,
    val publicHost: String,
    val publicKey: String,
    val port: Int = VpnDefaults.port,
    val subnetCidr: String = VpnDefaults.subnetCidr,
    val interfaceName: String = VpnDefaults.interfaceName,
    val dnsServers: List<String> = listOf("1.1.1.1", "1.0.0.1"),
    val healthEndpoint: String? = null,
)

@Serializable
data class VpnNode(
    val id: String,
    val nodeName: String,
    val region: String,
    val publicHost: String,
    val publicKey: String,
    val port: Int,
    val subnetCidr: String,
    val interfaceName: String,
    val dnsServers: List<String>,
    val healthEndpoint: String? = null,
    val status: VpnNodeStatus = VpnNodeStatus.ACTIVE,
    val allocatedPeers: Int = 0,
)

@Serializable
data class NodeCatalogResponse(
    val nodes: List<VpnNode>,
)

@Serializable
data class ClientProfileResponse(
    val userId: String,
    val displayName: String,
    val planName: String,
    val vpnEnabled: Boolean,
)

@Serializable
data class ClientRegionSummary(
    val regionId: String,
    val displayName: String,
    val nodeCount: Int,
    val available: Boolean,
)

@Serializable
data class ClientRegionsResponse(
    val regions: List<ClientRegionSummary>,
)

@Serializable
data class ClientDeviceRegistrationRequest(
    val userId: String,
    val deviceName: String,
    val platform: DevicePlatform = DevicePlatform.UNKNOWN,
    val preferredRegion: String? = null,
)

@Serializable
data class ClientDevice(
    val deviceId: String,
    val userId: String,
    val deviceName: String,
    val platform: DevicePlatform,
    val status: ClientDeviceStatus,
    val preferredRegion: String? = null,
    val assignedPeerId: String? = null,
    val assignedNodeId: String? = null,
    val assignedRegion: String? = null,
    val lastProvisionedAtIso: String? = null,
)

@Serializable
data class ClientDevicesResponse(
    val devices: List<ClientDevice>,
)

@Serializable
data class ClientDeviceDeletionResponse(
    val deviceId: String,
    val revoked: Boolean,
)

@Serializable
data class VpnPeerProvisionRequest(
    val userId: String,
    val deviceName: String,
    val clientPublicKey: String,
    val devicePlatform: DevicePlatform = DevicePlatform.UNKNOWN,
    val preferredRegion: String? = null,
    val preferredNodeId: String? = null,
    val allowedIps: List<String> = listOf("0.0.0.0/0", "::/0"),
    val dnsServers: List<String>? = null,
)

@Serializable
data class VpnPeerProvisionResponse(
    val peerId: String,
    val nodeId: String,
    val regionId: String,
    val endpoint: String,
    val serverPublicKey: String,
    val clientAddress: String,
    val dnsServers: List<String>,
    val allowedIps: List<String>,
    val persistentKeepaliveSeconds: Int = VpnDefaults.keepaliveSeconds,
    val clientConfigTemplate: String,
)

@Serializable
data class NodePeerAssignment(
    val peerId: String,
    val comment: String,
    val clientPublicKey: String,
    val clientAddress: String,
)

@Serializable
data class NodePeerSyncResponse(
    val nodeId: String,
    val interfaceName: String,
    val peers: List<NodePeerAssignment>,
)

@Serializable
data class ClientVpnStatusResponse(
    val userId: String,
    val activeDevices: Int,
    val devices: List<ClientDevice>,
)

@Serializable
data class AdminPeerRecord(
    val peerId: String,
    val userId: String,
    val deviceName: String,
    val nodeId: String,
    val regionId: String,
    val clientAddress: String,
    val endpoint: String,
)

@Serializable
data class AdminPeerCatalogResponse(
    val peers: List<AdminPeerRecord>,
)
