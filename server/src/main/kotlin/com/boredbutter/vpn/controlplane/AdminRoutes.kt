package com.boredbutter.vpn.controlplane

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
