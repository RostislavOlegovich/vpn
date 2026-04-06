package com.boredbutter.vpn.server.persistence.inmemory

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.server.persistence.model.ProvisionedPeer
import com.boredbutter.vpn.server.persistence.repository.DeviceRepository
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.boredbutter.vpn.server.support.slugify

class InMemoryNodeRepository : NodeRepository {
    private val nodes = linkedMapOf<String, VpnNode>()
    private var sequence = 0

    override fun count(): Int = nodes.size

    override fun list(): List<VpnNode> = nodes.values.toList()

    override fun findById(nodeId: String): VpnNode? = nodes[nodeId]

    override fun findByNodeNameOrPublicHost(nodeName: String, publicHost: String): VpnNode? =
        nodes.values.firstOrNull {
            it.nodeName.equals(nodeName, ignoreCase = true) || it.publicHost.equals(publicHost, ignoreCase = true)
        }

    override fun save(node: VpnNode): VpnNode {
        nodes[node.id] = node
        return node
    }

    override fun nextId(nodeName: String): String {
        sequence += 1
        return "${nodeName.slugify()}-$sequence"
    }
}

class InMemoryDeviceRepository : DeviceRepository {
    private val devices = linkedMapOf<String, ClientDevice>()
    private var sequence = 0

    override fun listByUser(userId: String): List<ClientDevice> =
        devices.values.filter { it.userId == userId }

    override fun findById(deviceId: String): ClientDevice? = devices[deviceId]

    override fun findByUserAndName(userId: String, deviceName: String): ClientDevice? =
        devices.values.firstOrNull {
            it.userId == userId && it.deviceName.equals(deviceName, ignoreCase = true)
        }

    override fun save(device: ClientDevice): ClientDevice {
        devices[device.deviceId] = device
        return device
    }

    override fun nextId(): String {
        sequence += 1
        return "device-$sequence"
    }
}

class InMemoryPeerRepository : PeerRepository {
    private val peers = linkedMapOf<String, ProvisionedPeer>()
    private var sequence = 0

    override fun count(): Int = peers.size

    override fun list(): List<ProvisionedPeer> = peers.values.toList()

    override fun findById(peerId: String): ProvisionedPeer? = peers[peerId]

    override fun findByUserAndDevice(userId: String, deviceName: String): ProvisionedPeer? =
        peers.values.firstOrNull {
            it.userId == userId && it.deviceName.equals(deviceName, ignoreCase = true)
        }

    override fun listByNode(nodeId: String): List<ProvisionedPeer> =
        peers.values.filter { it.nodeId == nodeId }

    override fun save(peer: ProvisionedPeer): ProvisionedPeer {
        peers[peer.peerId] = peer
        return peer
    }

    override fun delete(peerId: String): Boolean = peers.remove(peerId) != null

    override fun nextId(): String {
        sequence += 1
        return "peer-$sequence"
    }
}
