package com.boredbutter.vpn.server.service.admin

import com.boredbutter.vpn.controlplane.AdminPeerCatalogResponse
import com.boredbutter.vpn.controlplane.AdminPeerRecord
import com.boredbutter.vpn.controlplane.NodeCatalogResponse
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.boredbutter.vpn.server.service.contracts.AdminNodeQueryService
import com.boredbutter.vpn.server.service.contracts.AdminPeerQueryService
import com.boredbutter.vpn.server.support.withAllocatedPeers

class AdminNodeQueryServiceImpl(
    private val nodeRepository: NodeRepository,
    private val peerRepository: PeerRepository,
) : AdminNodeQueryService {
    override fun listNodes(): NodeCatalogResponse =
        NodeCatalogResponse(
            nodes = nodeRepository.list()
                .map { node -> node.withAllocatedPeers(peerRepository.countByNode(node.id)) }
                .sortedWith(compareBy(VpnNode::region, VpnNode::nodeName)),
        )
}

class AdminPeerQueryServiceImpl(
    private val peerRepository: PeerRepository,
    private val nodeRepository: NodeRepository,
) : AdminPeerQueryService {
    override fun listPeers(): AdminPeerCatalogResponse =
        AdminPeerCatalogResponse(
            peers = peerRepository.list()
                .map { peer ->
                    val node = nodeRepository.findById(peer.nodeId)
                        ?: throw IllegalStateException("Node ${peer.nodeId} is missing for peer ${peer.peerId}")
                    AdminPeerRecord(
                        peerId = peer.peerId,
                        userId = peer.userId,
                        deviceName = peer.deviceName,
                        nodeId = node.id,
                        regionId = node.region,
                        clientAddress = peer.clientAddress,
                        endpoint = "${node.publicHost}:${node.port}",
                    )
                }
                .sortedWith(compareBy(AdminPeerRecord::regionId, AdminPeerRecord::userId, AdminPeerRecord::deviceName)),
        )
}
