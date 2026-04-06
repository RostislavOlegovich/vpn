package com.boredbutter.vpn.data

import com.boredbutter.vpn.controlplane.ClientDevice
import com.boredbutter.vpn.controlplane.ClientDeviceDeletionResponse
import com.boredbutter.vpn.controlplane.ClientDeviceRegistrationRequest
import com.boredbutter.vpn.controlplane.ClientDevicesResponse
import com.boredbutter.vpn.controlplane.ClientProfileResponse
import com.boredbutter.vpn.controlplane.ClientRegionsResponse
import com.boredbutter.vpn.controlplane.ClientVpnStatusResponse
import com.boredbutter.vpn.controlplane.VpnPeerProvisionRequest
import com.boredbutter.vpn.controlplane.VpnPeerProvisionResponse

interface ControlPlaneRemoteDataSource {
    suspend fun getProfile(userId: String): ClientProfileResponse

    suspend fun getRegions(): ClientRegionsResponse

    suspend fun getDevices(userId: String): ClientDevicesResponse

    suspend fun getVpnStatus(userId: String): ClientVpnStatusResponse

    suspend fun registerDevice(request: ClientDeviceRegistrationRequest): ClientDevice

    suspend fun provision(request: VpnPeerProvisionRequest): VpnPeerProvisionResponse

    suspend fun revokeDevice(userId: String, deviceId: String): ClientDeviceDeletionResponse
}
