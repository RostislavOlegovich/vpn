package com.boredbutter.vpn.server.service.client

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceDeletionResponse
import com.boredbutter.vpn.controlplane.ClientDeviceRegistrationRequest
import com.boredbutter.vpn.controlplane.ClientDevicesResponse
import com.boredbutter.vpn.controlplane.ClientDeviceStatus
import com.boredbutter.vpn.controlplane.ClientProfileResponse
import com.boredbutter.vpn.controlplane.ClientRegionSummary
import com.boredbutter.vpn.controlplane.ClientRegionsResponse
import com.boredbutter.vpn.controlplane.ClientVpnStatusResponse
import com.boredbutter.vpn.controlplane.DevicePlatform
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.controlplane.VpnNodeStatus
import com.boredbutter.vpn.controlplane.VpnPeerProvisionRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionResponse
import com.boredbutter.vpn.server.persistence.model.ProvisionedPeer
import com.boredbutter.vpn.server.persistence.repository.DeviceRepository
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.boredbutter.vpn.server.service.contracts.ClientDeviceService
import com.boredbutter.vpn.server.service.contracts.ClientProfileService
import com.boredbutter.vpn.server.service.contracts.ClientRegionService
import com.boredbutter.vpn.server.service.contracts.ClientVpnProvisioningService
import com.boredbutter.vpn.server.support.allocateClientAddress
import com.boredbutter.vpn.server.support.buildClientConfigTemplate
import com.boredbutter.vpn.server.support.normalizeAllowedIps
import com.boredbutter.vpn.server.support.normalizeDnsServers
import com.boredbutter.vpn.server.support.requireText
import com.boredbutter.vpn.server.support.titleize

class ClientProfileServiceImpl : ClientProfileService {
    override fun currentUser(userId: String): ClientProfileResponse {
        val normalizedUserId = requireText(userId, "userId")
        return ClientProfileResponse(
            userId = normalizedUserId,
            displayName = titleize(normalizedUserId),
            planName = "Scaffold",
            vpnEnabled = true,
        )
    }
}

class ClientRegionServiceImpl(
    private val nodeRepository: NodeRepository,
) : ClientRegionService {
    override fun listRegions(): ClientRegionsResponse =
        ClientRegionsResponse(
            regions = nodeRepository.listActive()
                .groupBy { it.region }
                .map { (regionId, nodes) ->
                    ClientRegionSummary(
                        regionId = regionId,
                        displayName = titleize(regionId),
                        nodeCount = nodes.size,
                        available = nodes.isNotEmpty(),
                    )
                }
                .sortedBy(ClientRegionSummary::displayName),
        )
}

class ClientDeviceServiceImpl(
    private val deviceRepository: DeviceRepository,
    private val peerRepository: PeerRepository,
    private val deviceRegistry: ClientDeviceRegistry,
) : ClientDeviceService {
    override fun listDevices(userId: String): ClientDevicesResponse =
        ClientDevicesResponse(
            devices = deviceRepository.listByUser(requireText(userId, "userId"))
                .sortedWith(compareBy(ClientDevice::status, ClientDevice::deviceName)),
        )

    override fun registerDevice(request: ClientDeviceRegistrationRequest): ClientDevice =
        deviceRegistry.ensureDevice(
            userId = requireText(request.userId, "userId"),
            deviceName = requireText(request.deviceName, "deviceName"),
            platform = request.platform,
            preferredRegion = request.preferredRegion,
        )

    override fun deleteDevice(userId: String, deviceId: String): ClientDeviceDeletionResponse {
        val normalizedUserId = requireText(userId, "userId")
        val normalizedDeviceId = requireText(deviceId, "deviceId")
        val device = deviceRepository.findById(normalizedDeviceId)
            ?: throw NoSuchElementException("Device $normalizedDeviceId is not registered")
        require(device.userId == normalizedUserId) { "Device $normalizedDeviceId does not belong to $normalizedUserId" }

        val peerId = device.assignedPeerId
            ?: peerRepository.findByUserAndDevice(normalizedUserId, device.deviceName)?.peerId
        peerId?.let(peerRepository::delete)
        deviceRegistry.markRevoked(device)

        return ClientDeviceDeletionResponse(
            deviceId = normalizedDeviceId,
            revoked = true,
        )
    }
}

class ClientVpnProvisioningServiceImpl(
    private val nodeRepository: NodeRepository,
    private val deviceRepository: DeviceRepository,
    private val peerRepository: PeerRepository,
    private val deviceRegistry: ClientDeviceRegistry,
) : ClientVpnProvisioningService {
    override fun provisionPeer(request: VpnPeerProvisionRequest): VpnPeerProvisionResponse {
        val userId = requireText(request.userId, "userId")
        val deviceName = requireText(request.deviceName, "deviceName")
        val clientPublicKey = requireText(request.clientPublicKey, "clientPublicKey")
        val allowedIps = normalizeAllowedIps(request.allowedIps)

        val device = deviceRegistry.ensureDevice(
            userId = userId,
            deviceName = deviceName,
            platform = request.devicePlatform,
            preferredRegion = request.preferredRegion,
        )
        require(device.status != ClientDeviceStatus.REVOKED) { "Device ${device.deviceId} is revoked" }

        val existingPeer = peerRepository.findByUserAndDevice(userId, deviceName)
        if (existingPeer != null) {
            val existingNode = nodeRepository.findById(existingPeer.nodeId)
                ?: throw IllegalStateException("Node ${existingPeer.nodeId} is missing for peer ${existingPeer.peerId}")
            val updatedPeer = peerRepository.save(
                existingPeer.copy(
                    clientPublicKey = clientPublicKey,
                    clientAllowedIps = allowedIps,
                    dnsServers = normalizeDnsServers(existingPeer.dnsServers, request.dnsServers),
                )
            )
            deviceRegistry.markProvisioned(device, updatedPeer, existingNode)
            return updatedPeer.toProvisionResponse(existingNode)
        }

        val node = selectNode(request.preferredNodeId, request.preferredRegion ?: device.preferredRegion)
        val clientAddress = allocateClientAddress(
            subnetCidr = node.subnetCidr,
            hostOffset = 10L + peerRepository.countByNode(node.id),
        )
        val peer = peerRepository.save(
            ProvisionedPeer(
                peerId = peerRepository.nextId(),
                nodeId = node.id,
                userId = userId,
                deviceName = deviceName,
                clientPublicKey = clientPublicKey,
                clientAddress = clientAddress,
                clientAllowedIps = allowedIps,
                dnsServers = normalizeDnsServers(node.dnsServers, request.dnsServers),
            )
        )
        deviceRegistry.markProvisioned(device, peer, node)

        return peer.toProvisionResponse(node)
    }

    override fun vpnStatus(userId: String): ClientVpnStatusResponse {
        val normalizedUserId = requireText(userId, "userId")
        val devices = deviceRepository.listByUser(normalizedUserId)
            .sortedBy(ClientDevice::deviceName)
        return ClientVpnStatusResponse(
            userId = normalizedUserId,
            activeDevices = devices.count { it.status == ClientDeviceStatus.PROVISIONED },
            devices = devices,
        )
    }

    private fun selectNode(preferredNodeId: String?, preferredRegion: String?): VpnNode {
        val activeNodes = nodeRepository.listActive()
        require(activeNodes.isNotEmpty()) { "No active VPN nodes are registered yet" }

        val normalizedPreferredNodeId = preferredNodeId?.trim()?.takeIf(String::isNotEmpty)
        if (normalizedPreferredNodeId != null) {
            return nodeRepository.findById(normalizedPreferredNodeId)
                ?.takeIf { it.status == VpnNodeStatus.ACTIVE }
                ?: throw NoSuchElementException("Preferred node $normalizedPreferredNodeId is unavailable")
        }

        val normalizedPreferredRegion = preferredRegion?.trim()?.takeIf(String::isNotEmpty)
        val candidates = if (normalizedPreferredRegion == null) {
            activeNodes
        } else {
            activeNodes.filter { it.region.equals(normalizedPreferredRegion, ignoreCase = true) }
                .ifEmpty { throw NoSuchElementException("No active nodes are available in region $normalizedPreferredRegion") }
        }

        return candidates.minWithOrNull(
            compareBy<VpnNode> { peerRepository.countByNode(it.id) }
                .thenBy(VpnNode::nodeName)
        ) ?: throw IllegalStateException("No active VPN nodes are registered yet")
    }

    private fun ProvisionedPeer.toProvisionResponse(node: VpnNode): VpnPeerProvisionResponse =
        VpnPeerProvisionResponse(
            peerId = peerId,
            nodeId = node.id,
            regionId = node.region,
            endpoint = "${node.publicHost}:${node.port}",
            serverPublicKey = node.publicKey,
            clientAddress = clientAddress,
            dnsServers = dnsServers,
            allowedIps = clientAllowedIps,
            clientConfigTemplate = buildClientConfigTemplate(
                node = node,
                clientAddress = clientAddress,
                allowedIps = clientAllowedIps,
                dnsServers = dnsServers,
            ),
        )
}
