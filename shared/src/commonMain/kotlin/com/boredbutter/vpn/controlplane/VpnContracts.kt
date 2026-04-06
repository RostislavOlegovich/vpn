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
data class VpnPeerProvisionRequest(
    val userId: String,
    val deviceName: String,
    val clientPublicKey: String,
    val preferredNodeId: String? = null,
    val allowedIps: List<String> = listOf("0.0.0.0/0", "::/0"),
    val dnsServers: List<String>? = null,
)

@Serializable
data class VpnPeerProvisionResponse(
    val peerId: String,
    val nodeId: String,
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
