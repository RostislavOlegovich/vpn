package com.boredbutter.vpn.data

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceRegistrationRequest
import com.boredbutter.vpn.controlplane.ClientProfileResponse
import com.boredbutter.vpn.controlplane.ClientRegionSummary
import com.boredbutter.vpn.controlplane.ClientVpnStatusResponse
import com.boredbutter.vpn.controlplane.VpnPeerProvisionRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionResponse
import com.boredbutter.vpn.data.local.wireguard.WireGuardKeyStore
import com.boredbutter.vpn.domain.AppSettings
import com.boredbutter.vpn.domain.DashboardData
import com.boredbutter.vpn.domain.ProvisionedConfig
import com.boredbutter.vpn.domain.UserProfile
import com.boredbutter.vpn.domain.VpnDevice
import com.boredbutter.vpn.domain.VpnRegion
import com.boredbutter.vpn.domain.VpnRepository
import com.boredbutter.vpn.domain.VpnStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class DefaultVpnRepository(
    private val remoteDataSource: ControlPlaneRemoteDataSource,
    private val wireGuardKeyStore: WireGuardKeyStore,
) : VpnRepository {
    override suspend fun loadDashboard(session: AppSettings): DashboardData = coroutineScope {
        val userId = session.requireUserId()

        val profile = async { remoteDataSource.getProfile(userId).toDomain() }
        val regions = async { remoteDataSource.getRegions().regions.map(ClientRegionSummary::toDomain) }
        val status = async { remoteDataSource.getVpnStatus(userId).toDomain() }

        DashboardData(
            profile = profile.await(),
            status = status.await(),
            regions = regions.await(),
        )
    }

    override suspend fun loadRegions(session: AppSettings): List<VpnRegion> =
        remoteDataSource.getRegions().regions.map(ClientRegionSummary::toDomain)

    override suspend fun loadDevices(session: AppSettings): List<VpnDevice> =
        remoteDataSource.getDevices(
            userId = session.requireUserId(),
        ).devices.map(ClientDevice::toDomain)

    override suspend fun registerDevice(session: AppSettings): VpnDevice =
        remoteDataSource.registerDevice(
            request = ClientDeviceRegistrationRequest(
                userId = session.requireUserId(),
                deviceName = session.requireDeviceName(),
                platform = session.devicePlatform,
                preferredRegion = session.preferredRegionOrNull(),
            ),
        ).toDomain()

    override suspend fun provision(session: AppSettings): ProvisionedConfig =
        wireGuardKeyStore.getOrCreateKeyPair().let { keyPair ->
            remoteDataSource.provision(
                request = VpnPeerProvisionRequest(
                    userId = session.requireUserId(),
                    deviceName = session.requireDeviceName(),
                    clientPublicKey = keyPair.publicKeyBase64,
                    devicePlatform = session.devicePlatform,
                    preferredRegion = session.preferredRegionOrNull(),
                ),
            ).toDomain(
                keyPair = keyPair,
            )
        }

    override suspend fun revokeDevice(session: AppSettings, deviceId: String) {
        remoteDataSource.revokeDevice(
            userId = session.requireUserId(),
            deviceId = deviceId.trim().ifBlank { throw ApiException("Device id is required") },
        )
    }
}

private fun AppSettings.requireUserId(): String =
    normalizedUserId().ifBlank { throw ApiException("User id is required") }

private fun AppSettings.requireDeviceName(): String =
    normalizedDeviceName().ifBlank { throw ApiException("Device name is required") }

private fun ClientProfileResponse.toDomain(): UserProfile =
    UserProfile(
        userId = userId,
        displayName = displayName,
        planName = planName,
        vpnEnabled = vpnEnabled,
    )

private fun ClientVpnStatusResponse.toDomain(): VpnStatus =
    VpnStatus(
        userId = userId,
        activeDevices = activeDevices,
        devices = devices.map(ClientDevice::toDomain),
    )

private fun ClientRegionSummary.toDomain(): VpnRegion =
    VpnRegion(
        id = regionId,
        displayName = displayName,
        nodeCount = nodeCount,
        available = available,
    )

private fun ClientDevice.toDomain(): VpnDevice =
    VpnDevice(
        id = deviceId,
        name = deviceName,
        platform = platform,
        status = status,
        preferredRegion = preferredRegion,
        assignedNodeId = assignedNodeId,
        assignedRegion = assignedRegion,
        assignedPeerId = assignedPeerId,
        lastProvisionedAtIso = lastProvisionedAtIso,
    )

private fun VpnPeerProvisionResponse.toDomain(
    keyPair: com.boredbutter.vpn.data.local.wireguard.WireGuardKeyPair,
): ProvisionedConfig =
    ProvisionedConfig(
        peerId = peerId,
        nodeId = nodeId,
        regionId = regionId,
        endpoint = endpoint,
        clientAddress = clientAddress,
        serverPublicKey = serverPublicKey,
        dnsServers = dnsServers,
        allowedIps = allowedIps,
        keepaliveSeconds = persistentKeepaliveSeconds,
        clientConfigTemplate = clientConfigTemplate.replace(
            oldValue = "<generate-on-device>",
            newValue = keyPair.privateKeyBase64,
        ),
        clientPublicKey = keyPair.publicKeyBase64,
    )
