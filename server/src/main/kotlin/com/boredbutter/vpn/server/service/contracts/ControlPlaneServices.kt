package com.boredbutter.vpn.server.service.contracts

import com.boredbutter.vpn.controlplane.AdminPeerCatalogResponse
import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceDeletionResponse
import com.boredbutter.vpn.controlplane.ClientDeviceRegistrationRequest
import com.boredbutter.vpn.controlplane.ClientDevicesResponse
import com.boredbutter.vpn.controlplane.ClientProfileResponse
import com.boredbutter.vpn.controlplane.ClientRegionsResponse
import com.boredbutter.vpn.controlplane.ClientVpnStatusResponse
import com.boredbutter.vpn.controlplane.ControlPlaneOverviewResponse
import com.boredbutter.vpn.controlplane.NodeCatalogResponse
import com.boredbutter.vpn.controlplane.NodePeerSyncResponse
import com.boredbutter.vpn.controlplane.ServerHealthResponse
import com.boredbutter.vpn.controlplane.VpnNode
import com.boredbutter.vpn.controlplane.VpnNodeRegistrationRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionResponse

interface SystemQueryService {
    fun overview(): ControlPlaneOverviewResponse
    fun health(): ServerHealthResponse
}

interface ClientProfileService {
    fun currentUser(userId: String): ClientProfileResponse
}

interface ClientRegionService {
    fun listRegions(): ClientRegionsResponse
}

interface ClientDeviceService {
    fun listDevices(userId: String): ClientDevicesResponse
    fun registerDevice(request: ClientDeviceRegistrationRequest): ClientDevice
    fun deleteDevice(userId: String, deviceId: String): ClientDeviceDeletionResponse
}

interface ClientVpnProvisioningService {
    fun provisionPeer(request: VpnPeerProvisionRequest): VpnPeerProvisionResponse
    fun vpnStatus(userId: String): ClientVpnStatusResponse
}

interface AdminNodeQueryService {
    fun listNodes(): NodeCatalogResponse
}

interface AdminPeerQueryService {
    fun listPeers(): AdminPeerCatalogResponse
}

interface NodeRegistrationService {
    fun registerNode(request: VpnNodeRegistrationRequest): VpnNode
}

interface NodeSyncService {
    fun nodeSync(nodeId: String): NodePeerSyncResponse
}
