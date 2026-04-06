package com.boredbutter.vpn

import com.boredbutter.vpn.controlplane.ControlPlaneConfig
import com.boredbutter.vpn.controlplane.ErrorResponse
import com.boredbutter.vpn.controlplane.InMemoryVpnControlPlaneService
import com.boredbutter.vpn.controlplane.controlPlaneRoutes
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
    embeddedServer(Netty, port = SERVER_PORT, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    val controlPlane = InMemoryVpnControlPlaneService(ControlPlaneConfig.fromEnvironment())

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
        controlPlaneRoutes(controlPlane)
    }
}
