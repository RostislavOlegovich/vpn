package com.boredbutter.vpn.server.api.routes

import com.boredbutter.vpn.server.service.contracts.AdminNodeQueryService
import com.boredbutter.vpn.server.service.contracts.AdminPeerQueryService

import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.adminRoutes(
    nodeService: AdminNodeQueryService,
    peerService: AdminPeerQueryService,
) {
    route("/api/v1/admin") {
        get("/nodes") {
            call.respond(nodeService.listNodes())
        }
        get("/peers") {
            call.respond(peerService.listPeers())
        }
    }
}
