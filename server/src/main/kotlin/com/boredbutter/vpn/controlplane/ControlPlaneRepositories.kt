package com.boredbutter.vpn.controlplane

interface NodeRepository {
    fun count(): Int
    fun list(): List<VpnNode>
    fun findById(nodeId: String): VpnNode?
    fun findByNodeNameOrPublicHost(nodeName: String, publicHost: String): VpnNode?
    fun save(node: VpnNode): VpnNode
    fun nextId(nodeName: String): String

    fun listActive(): List<VpnNode> =
        list().filter { it.status == VpnNodeStatus.ACTIVE }
}

interface DeviceRepository {
    fun listByUser(userId: String): List<ClientDevice>
    fun findById(deviceId: String): ClientDevice?
    fun findByUserAndName(userId: String, deviceName: String): ClientDevice?
    fun save(device: ClientDevice): ClientDevice
    fun nextId(): String
}

interface PeerRepository {
    fun count(): Int
    fun list(): List<ProvisionedPeer>
    fun findById(peerId: String): ProvisionedPeer?
    fun findByUserAndDevice(userId: String, deviceName: String): ProvisionedPeer?
    fun listByNode(nodeId: String): List<ProvisionedPeer>
    fun save(peer: ProvisionedPeer): ProvisionedPeer
    fun delete(peerId: String): Boolean
    fun nextId(): String

    fun countByNode(nodeId: String): Int = listByNode(nodeId).size
}
