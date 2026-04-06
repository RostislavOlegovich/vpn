package com.boredbutter.vpn.server.api.routes

import com.boredbutter.vpn.controlplane.VpnNodeRegistrationRequest
import com.boredbutter.vpn.server.service.contracts.NodeRegistrationService
import com.boredbutter.vpn.server.service.contracts.NodeSyncService

import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.nodeRoutes(
    registrationService: NodeRegistrationService,
    syncService: NodeSyncService,
) {
    route("/api/v1/node") {
        post("/register") {
            val request = call.receive<VpnNodeRegistrationRequest>()
            call.respond(HttpStatusCode.Created, registrationService.registerNode(request))
        }
        get("/{nodeId}/sync") {
            val nodeId = call.parameters["nodeId"] ?: throw IllegalArgumentException("nodeId is required")
            call.respond(syncService.nodeSync(nodeId))
        }
    }
}
