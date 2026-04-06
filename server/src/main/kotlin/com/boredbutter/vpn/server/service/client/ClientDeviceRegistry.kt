package com.boredbutter.vpn.server.service.client

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceStatus
import com.boredbutter.vpn.controlplane.DevicePlatform
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.server.persistence.model.ProvisionedPeer
import com.boredbutter.vpn.server.persistence.repository.DeviceRepository
import java.time.Instant

class ClientDeviceRegistry(
    private val deviceRepository: DeviceRepository,
) {
    fun ensureDevice(
        userId: String,
        deviceName: String,
        platform: DevicePlatform,
        preferredRegion: String?,
    ): ClientDevice {
        val existing = deviceRepository.findByUserAndName(userId, deviceName)
        if (existing != null) {
            val nextPlatform = if (platform == DevicePlatform.UNKNOWN) existing.platform else platform
            return deviceRepository.save(
                existing.copy(
                    platform = nextPlatform,
                    preferredRegion = preferredRegion?.trim()?.takeIf(String::isNotEmpty) ?: existing.preferredRegion,
                )
            )
        }

        return deviceRepository.save(
            ClientDevice(
                deviceId = deviceRepository.nextId(),
                userId = userId,
                deviceName = deviceName,
                platform = platform,
                status = ClientDeviceStatus.REGISTERED,
                preferredRegion = preferredRegion?.trim()?.takeIf(String::isNotEmpty),
            )
        )
    }

    fun markProvisioned(device: ClientDevice, peer: ProvisionedPeer, node: VpnNode): ClientDevice =
        deviceRepository.save(
            device.copy(
                status = ClientDeviceStatus.PROVISIONED,
                assignedPeerId = peer.peerId,
                assignedNodeId = node.id,
                assignedRegion = node.region,
                lastProvisionedAtIso = Instant.now().toString(),
            )
        )

    fun markRevoked(device: ClientDevice): ClientDevice =
        deviceRepository.save(
            device.copy(
                status = ClientDeviceStatus.REVOKED,
                assignedPeerId = null,
                assignedNodeId = null,
                assignedRegion = null,
                lastProvisionedAtIso = Instant.now().toString(),
            )
        )
}
