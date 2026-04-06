package com.boredbutter.vpn.controlplane

private data class ProvisionedPeer(
    val peerId: String,
    val nodeId: String,
    val userId: String,
    val deviceName: String,
    val clientPublicKey: String,
    val clientAddress: String,
    val clientAllowedIps: List<String>,
    val dnsServers: List<String>,
)

interface VpnControlPlaneService {
    fun overview(): ControlPlaneOverviewResponse
    fun health(): ServerHealthResponse
    fun listNodes(): NodeCatalogResponse
    fun registerNode(request: VpnNodeRegistrationRequest): VpnNode
    fun provisionPeer(request: VpnPeerProvisionRequest): VpnPeerProvisionResponse
    fun nodeSync(nodeId: String): NodePeerSyncResponse
}

class InMemoryVpnControlPlaneService(
    private val config: ControlPlaneConfig,
) : VpnControlPlaneService {
    private val nodes = linkedMapOf<String, VpnNode>()
    private val peers = linkedMapOf<String, ProvisionedPeer>()

    override fun overview(): ControlPlaneOverviewResponse =
        ControlPlaneOverviewResponse(
            service = config.serviceName,
            role = "Control-plane API for WireGuard node registration, peer provisioning, and node sync.",
            recommendedDeployment = "Ktor control plane + one or more Linux WireGuard nodes with periodic sync.",
            supportedProtocol = config.supportedProtocol,
            routes = listOf(
                ApiRouteDescriptor("GET", "/api/v1/health", "Health check for the control plane."),
                ApiRouteDescriptor("GET", "/api/v1/nodes", "List registered Linux VPN nodes."),
                ApiRouteDescriptor("POST", "/api/v1/nodes/register", "Register or refresh a WireGuard node."),
                ApiRouteDescriptor("POST", "/api/v1/peers/provision", "Allocate a client peer on an active node."),
                ApiRouteDescriptor("GET", "/api/v1/nodes/{nodeId}/sync", "Return desired peers for a node sync agent."),
            ),
        )

    override fun health(): ServerHealthResponse =
        ServerHealthResponse(
            status = "ok",
            service = config.serviceName,
            supportedProtocol = config.supportedProtocol,
            registeredNodes = nodes.size,
            provisionedPeers = peers.size,
        )

    override fun listNodes(): NodeCatalogResponse =
        NodeCatalogResponse(
            nodes = nodes.values.sortedWith(compareBy(VpnNode::region, VpnNode::nodeName)),
        )

    override fun registerNode(request: VpnNodeRegistrationRequest): VpnNode {
        val nodeName = request.nodeName.trim()
        val region = request.region.trim()
        val publicHost = request.publicHost.trim()
        val publicKey = request.publicKey.trim()
        val interfaceName = request.interfaceName.trim()
        val dnsServers = normalizeDnsServers(request.dnsServers)

        require(nodeName.isNotEmpty()) { "nodeName must not be blank" }
        require(region.isNotEmpty()) { "region must not be blank" }
        require(publicHost.isNotEmpty()) { "publicHost must not be blank" }
        require(publicKey.isNotEmpty()) { "publicKey must not be blank" }
        require(interfaceName.isNotEmpty()) { "interfaceName must not be blank" }
        require(request.port in 1..65535) { "port must be within 1..65535" }
        parseCidr(request.subnetCidr)

        val existing = nodes.values.firstOrNull {
            it.nodeName.equals(nodeName, ignoreCase = true) || it.publicHost.equals(publicHost, ignoreCase = true)
        }
        val node = if (existing == null) {
            VpnNode(
                id = nextNodeId(nodeName),
                nodeName = nodeName,
                region = region,
                publicHost = publicHost,
                publicKey = publicKey,
                port = request.port,
                subnetCidr = request.subnetCidr,
                interfaceName = interfaceName,
                dnsServers = dnsServers,
                healthEndpoint = request.healthEndpoint?.trim()?.takeIf(String::isNotEmpty),
            )
        } else {
            existing.copy(
                nodeName = nodeName,
                region = region,
                publicHost = publicHost,
                publicKey = publicKey,
                port = request.port,
                subnetCidr = request.subnetCidr,
                interfaceName = interfaceName,
                dnsServers = dnsServers,
                healthEndpoint = request.healthEndpoint?.trim()?.takeIf(String::isNotEmpty),
                status = VpnNodeStatus.ACTIVE,
            )
        }

        nodes[node.id] = node.copy(allocatedPeers = peers.values.count { it.nodeId == node.id })
        return nodes.getValue(node.id)
    }

    override fun provisionPeer(request: VpnPeerProvisionRequest): VpnPeerProvisionResponse {
        val userId = request.userId.trim()
        val deviceName = request.deviceName.trim()
        val clientPublicKey = request.clientPublicKey.trim()
        val allowedIps = normalizeAllowedIps(request.allowedIps)

        require(userId.isNotEmpty()) { "userId must not be blank" }
        require(deviceName.isNotEmpty()) { "deviceName must not be blank" }
        require(clientPublicKey.isNotEmpty()) { "clientPublicKey must not be blank" }

        val existing = peers.values.firstOrNull { it.userId == userId && it.deviceName == deviceName }
        if (existing != null) {
            val existingNode = nodes[existing.nodeId]
                ?: throw IllegalStateException("Node ${existing.nodeId} is missing for peer ${existing.peerId}")
            val updatedPeer = existing.copy(
                clientPublicKey = clientPublicKey,
                clientAllowedIps = allowedIps,
                dnsServers = normalizeDnsServers(request.dnsServers ?: existing.dnsServers),
            )
            peers[existing.peerId] = updatedPeer
            return toProvisionResponse(updatedPeer, existingNode)
        }

        val node = selectNode(request.preferredNodeId)
        val peersOnNode = peers.values.count { it.nodeId == node.id }
        val clientAddress = hostAddressWithMask(node.subnetCidr, hostOffset = 10L + peersOnNode, mask = 32)
        val peerId = "peer-${peers.size + 1}"

        val peer = ProvisionedPeer(
            peerId = peerId,
            nodeId = node.id,
            userId = userId,
            deviceName = deviceName,
            clientPublicKey = clientPublicKey,
            clientAddress = clientAddress,
            clientAllowedIps = allowedIps,
            dnsServers = normalizeDnsServers(request.dnsServers ?: node.dnsServers),
        )
        peers[peerId] = peer
        nodes[node.id] = node.copy(allocatedPeers = peersOnNode + 1)

        return toProvisionResponse(peer, nodes.getValue(node.id))
    }

    override fun nodeSync(nodeId: String): NodePeerSyncResponse {
        val node = nodes[nodeId] ?: throw NoSuchElementException("Node $nodeId is not registered")
        val assignments = peers.values
            .filter { it.nodeId == nodeId }
            .sortedWith(compareBy(ProvisionedPeer::userId, ProvisionedPeer::deviceName))
            .map { peer ->
                NodePeerAssignment(
                    peerId = peer.peerId,
                    comment = "${peer.userId}:${peer.deviceName}",
                    clientPublicKey = peer.clientPublicKey,
                    clientAddress = peer.clientAddress,
                )
            }
        return NodePeerSyncResponse(
            nodeId = nodeId,
            interfaceName = node.interfaceName,
            peers = assignments,
        )
    }

    private fun toProvisionResponse(peer: ProvisionedPeer, node: VpnNode): VpnPeerProvisionResponse =
        VpnPeerProvisionResponse(
            peerId = peer.peerId,
            nodeId = node.id,
            endpoint = "${node.publicHost}:${node.port}",
            serverPublicKey = node.publicKey,
            clientAddress = peer.clientAddress,
            dnsServers = peer.dnsServers,
            allowedIps = peer.clientAllowedIps,
            clientConfigTemplate = buildClientConfigTemplate(
                node = node,
                clientAddress = peer.clientAddress,
                allowedIps = peer.clientAllowedIps,
                dnsServers = peer.dnsServers,
            ),
        )

    private fun selectNode(preferredNodeId: String?): VpnNode {
        val normalizedPreferredNodeId = preferredNodeId?.trim()?.takeIf(String::isNotEmpty)
        if (normalizedPreferredNodeId != null) {
            return nodes[normalizedPreferredNodeId]
                ?.takeIf { it.status == VpnNodeStatus.ACTIVE }
                ?: throw NoSuchElementException("Preferred node $normalizedPreferredNodeId is unavailable")
        }
        return nodes.values.firstOrNull { it.status == VpnNodeStatus.ACTIVE }
            ?: throw IllegalStateException("No active VPN nodes are registered yet")
    }

    private fun normalizeDnsServers(rawDnsServers: List<String>?): List<String> =
        rawDnsServers
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }
            ?: config.defaultDnsServers

    private fun normalizeAllowedIps(rawAllowedIps: List<String>): List<String> =
        rawAllowedIps
            .map(String::trim)
            .filter(String::isNotEmpty)
            .ifEmpty { listOf("0.0.0.0/0", "::/0") }

    private fun nextNodeId(nodeName: String): String {
        val slug = nodeName
            .lowercase()
            .map { char -> if (char.isLetterOrDigit()) char else '-' }
            .joinToString("")
            .trim('-')
            .ifEmpty { "node" }
        return "$slug-${nodes.size + 1}"
    }

    private fun buildClientConfigTemplate(
        node: VpnNode,
        clientAddress: String,
        allowedIps: List<String>,
        dnsServers: List<String>,
    ): String =
        """
        [Interface]
        PrivateKey = <generate-on-device>
        Address = $clientAddress
        DNS = ${dnsServers.joinToString(", ")}

        [Peer]
        PublicKey = ${node.publicKey}
        AllowedIPs = ${allowedIps.joinToString(", ")}
        Endpoint = ${node.publicHost}:${node.port}
        PersistentKeepalive = ${VpnDefaults.keepaliveSeconds}
        """.trimIndent()
}

private data class ParsedCidr(
    val networkBase: Long,
    val prefix: Int,
) {
    val hostBits: Int = 32 - prefix
    val maxUsableHostOffset: Long = (1L shl hostBits) - 2
}

private fun parseCidr(cidr: String): ParsedCidr {
    val parts = cidr.trim().split("/", limit = 2)
    require(parts.size == 2) { "subnetCidr must be in IPv4 CIDR form, for example 10.80.0.0/24" }

    val prefix = parts[1].toIntOrNull()
        ?: throw IllegalArgumentException("CIDR prefix must be a number")
    require(prefix in 16..30) { "Only IPv4 pools between /16 and /30 are supported in this scaffold" }

    val ipValue = ipv4ToLong(parts[0])
    val mask = ((0xffffffffL shl (32 - prefix)) and 0xffffffffL)
    return ParsedCidr(networkBase = ipValue and mask, prefix = prefix)
}

private fun hostAddressWithMask(subnetCidr: String, hostOffset: Long, mask: Int): String {
    val parsed = parseCidr(subnetCidr)
    require(hostOffset in 1..parsed.maxUsableHostOffset) { "Subnet $subnetCidr is exhausted" }
    return "${longToIpv4(parsed.networkBase + hostOffset)}/$mask"
}

private fun ipv4ToLong(ipv4: String): Long {
    val octets = ipv4.split(".")
    require(octets.size == 4) { "IPv4 address must contain four octets" }

    return octets.fold(0L) { acc, octet ->
        val value = octet.toIntOrNull()
            ?: throw IllegalArgumentException("IPv4 octets must be numeric")
        require(value in 0..255) { "IPv4 octets must be within 0..255" }
        (acc shl 8) + value
    }
}

private fun longToIpv4(value: Long): String =
    listOf(24, 16, 8, 0)
        .joinToString(".") { shift -> ((value shr shift) and 0xff).toString() }
