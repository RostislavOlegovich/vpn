package com.boredbutter.vpn

import com.boredbutter.vpn.controlplane.ControlPlaneConfig
import com.boredbutter.vpn.controlplane.ClientDeviceRegistry
import com.boredbutter.vpn.controlplane.ClientDeviceServiceImpl
import com.boredbutter.vpn.controlplane.ClientProfileServiceImpl
import com.boredbutter.vpn.controlplane.ClientRegionServiceImpl
import com.boredbutter.vpn.controlplane.ClientVpnProvisioningServiceImpl
import com.boredbutter.vpn.controlplane.ErrorResponse
import com.boredbutter.vpn.controlplane.AdminNodeQueryServiceImpl
import com.boredbutter.vpn.controlplane.AdminPeerQueryServiceImpl
import com.boredbutter.vpn.controlplane.NodeRegistrationServiceImpl
import com.boredbutter.vpn.controlplane.NodeSyncServiceImpl
import com.boredbutter.vpn.controlplane.buildRepositoryBundle
import com.boredbutter.vpn.controlplane.SystemQueryServiceImpl
import com.boredbutter.vpn.controlplane.adminRoutes
import com.boredbutter.vpn.controlplane.clientRoutes
import com.boredbutter.vpn.controlplane.nodeRoutes
import com.boredbutter.vpn.controlplane.systemRoutes
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

fun main() {
    embeddedServer(
        factory = Netty,
        port = SERVER_PORT,
        host = "0.0.0.0",
        module = Application::module
    ).start(wait = true)
}

fun Application.module() {
    val config = ControlPlaneConfig.fromEnvironment()
    val repositories = buildRepositoryBundle(config)
    monitor.subscribe(ApplicationStopped) {
        repositories.closeable?.close()
    }

    val nodeRepository = repositories.nodeRepository
    val deviceRepository = repositories.deviceRepository
    val peerRepository = repositories.peerRepository

    val deviceRegistry = ClientDeviceRegistry(deviceRepository)

    val systemService = SystemQueryServiceImpl(config, nodeRepository, peerRepository)
    val profileService = ClientProfileServiceImpl()
    val regionService = ClientRegionServiceImpl(nodeRepository)
    val deviceService = ClientDeviceServiceImpl(deviceRepository, peerRepository, deviceRegistry)
    val vpnProvisioningService = ClientVpnProvisioningServiceImpl(
        nodeRepository = nodeRepository,
        deviceRepository = deviceRepository,
        peerRepository = peerRepository,
        deviceRegistry = deviceRegistry,
    )
    val adminNodeService = AdminNodeQueryServiceImpl(nodeRepository, peerRepository)
    val adminPeerService = AdminPeerQueryServiceImpl(peerRepository, nodeRepository)
    val nodeRegistrationService = NodeRegistrationServiceImpl(config, nodeRepository, peerRepository)
    val nodeSyncService = NodeSyncServiceImpl(nodeRepository, peerRepository)

    install(ContentNegotiation) {
        json(
            Json {
                prettyPrint = true
                explicitNulls = false
                ignoreUnknownKeys = true
            }
        )
    }
    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(cause.message ?: "Bad request"))
        }
        exception<IllegalStateException> { call, cause ->
            call.respond(HttpStatusCode.Conflict, ErrorResponse(cause.message ?: "Conflict"))
        }
        exception<NoSuchElementException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(cause.message ?: "Not found"))
        }
    }

    routing {
        systemRoutes(systemService)
        clientRoutes(profileService, regionService, deviceService, vpnProvisioningService)
        adminRoutes(adminNodeService, adminPeerService)
        nodeRoutes(nodeRegistrationService, nodeSyncService)
    }
}
