package com.boredbutter.vpn.server.service.system

import com.boredbutter.vpn.controlplane.ApiAudience
import com.boredbutter.vpn.controlplane.ApiRouteDescriptor
import com.boredbutter.vpn.controlplane.ControlPlaneOverviewResponse
import com.boredbutter.vpn.controlplane.ServerHealthResponse
import com.boredbutter.vpn.server.config.ControlPlaneConfig
import com.boredbutter.vpn.server.persistence.repository.NodeRepository
import com.boredbutter.vpn.server.persistence.repository.PeerRepository
import com.boredbutter.vpn.server.service.contracts.SystemQueryService

class SystemQueryServiceImpl(
    private val config: ControlPlaneConfig,
    private val nodeRepository: NodeRepository,
    private val peerRepository: PeerRepository,
) : SystemQueryService {
    override fun overview(): ControlPlaneOverviewResponse =
        ControlPlaneOverviewResponse(
            service = config.serviceName,
            role = "Control-plane API split into system, client, admin, and node surfaces.",
            recommendedDeployment = "Ktor control plane + one or more Linux WireGuard nodes with periodic sync.",
            supportedProtocol = config.supportedProtocol,
            routes = listOf(
                ApiRouteDescriptor(ApiAudience.SYSTEM, "GET", "/api/v1/system/info", "Describe the control plane."),
                ApiRouteDescriptor(ApiAudience.SYSTEM, "GET", "/api/v1/system/health", "Health check for monitoring."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "GET", "/api/v1/client/me", "Return the current client profile."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "GET", "/api/v1/client/regions", "List VPN regions exposed to the app."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "GET", "/api/v1/client/devices", "List the current user's devices."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "POST", "/api/v1/client/devices", "Register a client device."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "DELETE", "/api/v1/client/devices/{deviceId}", "Revoke a client device."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "POST", "/api/v1/client/vpn/provision", "Allocate or refresh a VPN peer."),
                ApiRouteDescriptor(ApiAudience.CLIENT, "GET", "/api/v1/client/vpn/status", "Show device connection status."),
                ApiRouteDescriptor(ApiAudience.ADMIN, "GET", "/api/v1/admin/nodes", "List registered VPN nodes."),
                ApiRouteDescriptor(ApiAudience.ADMIN, "GET", "/api/v1/admin/peers", "List provisioned peers."),
                ApiRouteDescriptor(ApiAudience.NODE, "POST", "/api/v1/node/register", "Register or refresh a WireGuard node."),
                ApiRouteDescriptor(ApiAudience.NODE, "GET", "/api/v1/node/{nodeId}/sync", "Return desired peers for a node sync agent."),
            ),
        )

    override fun health(): ServerHealthResponse =
        ServerHealthResponse(
            status = "ok",
            service = config.serviceName,
            supportedProtocol = config.supportedProtocol,
            registeredNodes = nodeRepository.count(),
            provisionedPeers = peerRepository.count(),
        )
}
