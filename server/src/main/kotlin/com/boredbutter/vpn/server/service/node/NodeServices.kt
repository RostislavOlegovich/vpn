package com.boredbutter.vpn.server.service.node

import com.boredbutter.vpn.controlplane.NodePeerAssignment
import com.boredbutter.vpn.controlplane.NodePeerSyncResponse
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.controlplane.VpnNodeRegistrationRequest
import com.boredbutter.vpn.controlplane.VpnNodeStatus
import com.boredbutter.vpn.server.config.ControlPlaneConfig
import com.boredbutter.vpn.server.persistence.model.ProvisionedPeer
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.boredbutter.vpn.server.service.contracts.NodeRegistrationService
import com.boredbutter.vpn.server.service.contracts.NodeSyncService
import com.boredbutter.vpn.server.support.normalizeDnsServers
import com.boredbutter.vpn.server.support.requireText
import com.boredbutter.vpn.server.support.validateCidr
import com.boredbutter.vpn.server.support.withAllocatedPeers

class NodeRegistrationServiceImpl(
    private val config: ControlPlaneConfig,
    private val nodeRepository: NodeRepository,
    private val peerRepository: PeerRepository,
) : NodeRegistrationService {
    override fun registerNode(request: VpnNodeRegistrationRequest): VpnNode {
        val nodeName = requireText(request.nodeName, "nodeName")
        val region = requireText(request.region, "region")
        val publicHost = requireText(request.publicHost, "publicHost")
        val publicKey = requireText(request.publicKey, "publicKey")
        val interfaceName = requireText(request.interfaceName, "interfaceName")
        val dnsServers = normalizeDnsServers(config.defaultDnsServers, request.dnsServers)

        require(request.port in 1..65535) { "port must be within 1..65535" }
        validateCidr(request.subnetCidr)

        val existing = nodeRepository.findByNodeNameOrPublicHost(nodeName, publicHost)
        val saved = nodeRepository.save(
            if (existing == null) {
                VpnNode(
                    id = nodeRepository.nextId(nodeName),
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
        )

        return saved.withAllocatedPeers(peerRepository.countByNode(saved.id))
    }
}

class NodeSyncServiceImpl(
    private val nodeRepository: NodeRepository,
    private val peerRepository: PeerRepository,
) : NodeSyncService {
    override fun nodeSync(nodeId: String): NodePeerSyncResponse {
        val normalizedNodeId = requireText(nodeId, "nodeId")
        val node = nodeRepository.findById(normalizedNodeId)
            ?: throw NoSuchElementException("Node $normalizedNodeId is not registered")

        val peers = peerRepository.listByNode(normalizedNodeId)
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
            nodeId = normalizedNodeId,
            interfaceName = node.interfaceName,
            peers = peers,
        )
    }
}
