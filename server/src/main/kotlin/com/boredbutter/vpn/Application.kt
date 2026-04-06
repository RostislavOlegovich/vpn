package com.boredbutter.vpn

import com.boredbutter.vpn.controlplane.ErrorResponse
import com.boredbutter.vpn.server.api.routes.adminRoutes
import com.boredbutter.vpn.server.api.routes.clientRoutes
import com.boredbutter.vpn.server.api.routes.nodeRoutes
import com.boredbutter.vpn.server.api.routes.systemRoutes
import com.boredbutter.vpn.server.config.ControlPlaneConfig
import com.boredbutter.vpn.server.persistence.buildRepositoryBundle
import com.boredbutter.vpn.server.service.admin.AdminNodeQueryServiceImpl
import com.boredbutter.vpn.server.service.admin.AdminPeerQueryServiceImpl
import com.boredbutter.vpn.server.service.client.ClientDeviceRegistry
import com.boredbutter.vpn.server.service.client.ClientDeviceServiceImpl
import com.boredbutter.vpn.server.service.client.ClientProfileServiceImpl
import com.boredbutter.vpn.server.service.client.ClientRegionServiceImpl
import com.boredbutter.vpn.server.service.client.ClientVpnProvisioningServiceImpl
import com.boredbutter.vpn.server.service.node.NodeRegistrationServiceImpl
import com.boredbutter.vpn.server.service.node.NodeSyncServiceImpl
import com.boredbutter.vpn.server.service.system.SystemQueryServiceImpl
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
