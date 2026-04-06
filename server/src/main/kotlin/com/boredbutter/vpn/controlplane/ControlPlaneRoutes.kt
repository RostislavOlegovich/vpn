package com.boredbutter.vpn.controlplane

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.controlPlaneRoutes(service: VpnControlPlaneService) {
    get("/") {
        call.respond(service.overview())
    }
    get("/api/v1") {
        call.respond(service.overview())
    }
    get("/api/v1/health") {
        call.respond(service.health())
    }
    get("/api/v1/nodes") {
        call.respond(service.listNodes())
    }
    post("/api/v1/nodes/register") {
        val request = call.receive<VpnNodeRegistrationRequest>()
        call.respond(HttpStatusCode.Created, service.registerNode(request))
    }
    post("/api/v1/peers/provision") {
        val request = call.receive<VpnPeerProvisionRequest>()
        call.respond(HttpStatusCode.Created, service.provisionPeer(request))
    }
    get("/api/v1/nodes/{nodeId}/sync") {
        val nodeId = call.parameters["nodeId"] ?: throw IllegalArgumentException("nodeId is required")
        call.respond(service.nodeSync(nodeId))
    }
}
