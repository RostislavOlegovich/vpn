package com.boredbutter.vpn.server.api.routes

import com.boredbutter.vpn.server.service.contracts.SystemQueryService

import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.systemRoutes(service: SystemQueryService) {
    get("/") {
        call.respond(service.overview())
    }
    get("/api/v1") {
        call.respond(service.overview())
    }
    route("/api/v1/system") {
        get("/info") {
            call.respond(service.overview())
        }
        get("/health") {
            call.respond(service.health())
        }
    }
}
