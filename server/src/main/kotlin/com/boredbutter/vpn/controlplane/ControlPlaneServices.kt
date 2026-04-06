package com.boredbutter.vpn.controlplane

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
